import fs from "node:fs/promises";
import process from "node:process";

const COMMENT_MARKER = "<!-- ai-pr-review -->";
const GITHUB_API_URL = "https://api.github.com";
const OPENAI_API_URL = "https://api.openai.com/v1/responses";

const SKIP_FILE_PATTERNS = [
  /(^|\/)(dist|build|coverage|vendor)\//i,
  /\.min\.(js|css)$/i,
  /\.(gif|ico|jpeg|jpg|lock|map|mp3|mp4|pdf|png|svg|webp|woff2?)$/i,
  /(^|\/)(package-lock\.json|pnpm-lock\.ya?ml|yarn\.lock|Cargo\.lock|poetry\.lock)$/i,
  /\.snap$/i,
];

main().catch((error) => {
  console.error(error instanceof Error ? error.stack || error.message : error);
  process.exitCode = 1;
});

async function main() {
  const config = loadConfig();

  if (!config.openAiKey) {
    console.log("OPENAI_API_KEY is not set. Skipping review.");
    return;
  }

  const event = await loadGitHubEvent(config.eventPath);
  const pullRequest = event.pull_request;

  if (!pullRequest) {
    throw new Error("This script must run from a pull_request_target event.");
  }

  if (pullRequest.draft) {
    console.log("Draft pull request detected. Skipping review.");
    return;
  }

  const pullFiles = await listPullRequestFiles(config, pullRequest.number);
  const selection = selectFilesForReview(pullFiles, config);

  const review =
    selection.reviewableFiles.length > 0
      ? await requestOpenAiReview(config, pullRequest, selection)
      : {
          verdict: "no_issues",
          summary: "No reviewable text diff was available in this pull request.",
          findings: [],
        };

  const commentBody = formatCommentBody(review, selection, config);
  await upsertPullRequestComment(config, pullRequest.number, commentBody);
}

function loadConfig() {
  const repository = requireEnv("GITHUB_REPOSITORY");
  const [owner, repo] = repository.split("/");

  if (!owner || !repo) {
    throw new Error(`Invalid GITHUB_REPOSITORY value: ${repository}`);
  }

  return {
    owner,
    repo,
    repository,
    eventPath: requireEnv("GITHUB_EVENT_PATH"),
    githubToken: requireEnv("GITHUB_TOKEN"),
    openAiKey: process.env.OPENAI_API_KEY || "",
    model: process.env.OPENAI_MODEL || "gpt-5-mini",
    language: process.env.REVIEW_LANGUAGE || "English",
    maxFiles: parsePositiveInteger(process.env.REVIEW_MAX_FILES, 20),
    maxPatchChars: parsePositiveInteger(process.env.REVIEW_MAX_PATCH_CHARS, 120000),
    maxFindings: parsePositiveInteger(process.env.REVIEW_MAX_FINDINGS, 5),
  };
}

async function loadGitHubEvent(eventPath) {
  const raw = await fs.readFile(eventPath, "utf8");
  return JSON.parse(raw);
}

async function listPullRequestFiles(config, pullNumber) {
  const files = [];

  for (let page = 1; page < 11; page += 1) {
    const chunk = await githubRequest(
      config,
      `/repos/${config.owner}/${config.repo}/pulls/${pullNumber}/files?per_page=100&page=${page}`,
    );

    files.push(...chunk);

    if (chunk.length < 100) {
      break;
    }
  }

  return files;
}

function selectFilesForReview(files, config) {
  const sortedFiles = [...files].sort((left, right) => {
    const priorityDelta = getFileReviewPriority(right.filename) - getFileReviewPriority(left.filename);
    if (priorityDelta !== 0) {
      return priorityDelta;
    }

    return (right.changes || 0) - (left.changes || 0);
  });
  const reviewableFiles = [];
  const skippedFiles = [];
  const perFileBudget = Math.max(4000, Math.floor(config.maxPatchChars / Math.max(config.maxFiles, 1)));
  let remainingChars = config.maxPatchChars;

  for (const file of sortedFiles) {
    const skipReason = getSkipReason(file);

    if (skipReason) {
      skippedFiles.push({ path: file.filename, reason: skipReason });
      continue;
    }

    if (reviewableFiles.length >= config.maxFiles) {
      skippedFiles.push({ path: file.filename, reason: `Skipped after reaching file limit (${config.maxFiles}).` });
      continue;
    }

    if (remainingChars < 800) {
      skippedFiles.push({ path: file.filename, reason: "Skipped after reaching diff size budget." });
      continue;
    }

    const patchBudget = Math.min(perFileBudget, remainingChars);
    const patch = truncateText(file.patch, patchBudget);

    if (!patch) {
      skippedFiles.push({ path: file.filename, reason: "Skipped after reaching diff size budget." });
      continue;
    }

    reviewableFiles.push({
      path: file.filename,
      status: file.status,
      additions: file.additions,
      deletions: file.deletions,
      changes: file.changes,
      patch,
    });

    remainingChars -= patch.length;
  }

  return { reviewableFiles, skippedFiles };
}

function getFileReviewPriority(path) {
  if (
    path.startsWith("apps/api/src/main/java/com/podoal/application/service/") ||
    path.startsWith("apps/api/src/main/java/com/podoal/api/") ||
    path.startsWith("apps/api/src/main/java/com/podoal/domain/") ||
    path.startsWith("apps/api/src/main/resources/db/migration/")
  ) {
    return 5;
  }

  if (path === "apps/web/src/features/ticketing/api.ts" || path.startsWith("docs/api/")) {
    return 4;
  }

  if (path.startsWith("apps/web/src/") || path.includes("/src/test/")) {
    return 3;
  }

  if (path.startsWith("docs/architecture/")) {
    return 1;
  }

  return 2;
}

function getSkipReason(file) {
  if (!file.patch) {
    return "GitHub did not provide a text patch for this file.";
  }

  if (SKIP_FILE_PATTERNS.some((pattern) => pattern.test(file.filename))) {
    return "Generated, binary, or low-signal file.";
  }

  return "";
}

async function requestOpenAiReview(config, pullRequest, selection) {
  const response = await fetch(OPENAI_API_URL, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${config.openAiKey}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      model: config.model,
      store: false,
      max_output_tokens: 1400,
      instructions: buildReviewerInstructions(config.language, selection.reviewableFiles),
      input: buildReviewerInput(config, pullRequest, selection.reviewableFiles),
      text: {
        format: {
          type: "json_schema",
          name: "pr_review",
          strict: true,
          schema: buildReviewSchema(),
        },
      },
    }),
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(`OpenAI API request failed (${response.status}): ${errorText}`);
  }

  const payload = await response.json();
  const outputText = extractOutputText(payload);

  if (!outputText) {
    throw new Error("OpenAI API response did not contain output_text.");
  }

  return normalizeReview(JSON.parse(outputText), config.maxFindings);
}

function buildReviewerInstructions(language, reviewableFiles) {
  return [
    "You are a senior engineer reviewing a GitHub pull request.",
    "Focus on concrete bugs, regressions, security issues, broken edge cases, and maintainability problems that are likely to matter in production.",
    "Ignore formatting, style, naming, and subjective nits.",
    "Only report findings you can support from the diff. If you are unsure, omit the finding.",
    buildPodoalReviewFocus(reviewableFiles),
    `Write the summary and findings in ${language}.`,
    "Keep the summary to at most two sentences and each finding to at most three sentences.",
    "Use line_hint for the best-effort changed line number or hunk context from the patch.",
    "Return valid JSON only.",
  ]
    .filter(Boolean)
    .join(" ");
}

function buildReviewerInput(config, pullRequest, reviewableFiles) {
  const prBody = truncateText((pullRequest.body || "").trim(), 2000) || "(empty)";
  const fileSections = reviewableFiles
    .map((file) =>
      [
        `File: ${file.path}`,
        `Status: ${file.status}`,
        `Additions: ${file.additions}`,
        `Deletions: ${file.deletions}`,
        "Patch:",
        file.patch,
      ].join("\n"),
    )
    .join("\n\n---\n\n");

  return [
    "Repository context:",
    "Podoal is a ticket reservation system with apps/api (Spring Boot 4, Java 17, JPA) and apps/web (React 19, TypeScript, Vite).",
    "Critical invariants: the same seat must not be sold twice; HELD seats must either expire, be canceled, or be confirmed safely; SOLD seats must not return to AVAILABLE; web API calls must stay aligned with API controllers, DTOs, headers, and status codes.",
    "",
    `Repository: ${config.repository}`,
    `Pull request: #${pullRequest.number} ${pullRequest.title}`,
    `Base branch: ${pullRequest.base.ref}`,
    `Head branch: ${pullRequest.head.ref}`,
    "Pull request body:",
    prBody,
    "",
    "Changed files to review:",
    fileSections,
  ].join("\n");
}

function buildPodoalReviewFocus(reviewableFiles) {
  const paths = reviewableFiles.map((file) => file.path);
  const focus = [
    "Repository-specific focus for Podoal: prioritize issues that can break seat hold concurrency, hold expiration, reservation confirmation, cancellation, or API contract compatibility between apps/api and apps/web.",
    "Do not report prose-only documentation feedback unless the changed text would directly mislead implementation or operations.",
  ];

  if (paths.some((path) => path.startsWith("apps/api/"))) {
    focus.push(
      "For API changes, look for broken transaction boundaries, missing lock ordering or race protection around seat mutations, invalid state transitions among AVAILABLE/HELD/SOLD and HELD/CONFIRMED/CANCELED/EXPIRED, expired holds not releasing seats, and idempotency or validation regressions.",
    );
  }

  if (paths.some((path) => path.startsWith("apps/web/"))) {
    focus.push(
      "For web app changes, look for request path or payload mismatches with the Spring controllers and DTOs, client assumptions that ignore hold expiration or 409 conflicts, duplicate submit risks, and missing handling for API failures that can leave seat state stale.",
    );
  }

  if (
    paths.some(
      (path) =>
        path.startsWith("apps/api/src/main/java/com/podoal/api/") ||
        path.startsWith("apps/web/src/features/ticketing/api.") ||
        path.startsWith("docs/api/"),
    )
  ) {
    focus.push(
      "When API contract files are in scope, prefer findings about mismatched field names, required headers, status codes, or response shapes that will break callers.",
    );
  }

  if (paths.some((path) => path.includes("/src/test/"))) {
    focus.push(
      "You may mention missing regression coverage only when the diff changes concurrency or state-machine behavior in a way that is likely to escape existing tests.",
    );
  }

  return focus.join(" ");
}

function buildReviewSchema() {
  return {
    type: "object",
    additionalProperties: false,
    properties: {
      verdict: {
        type: "string",
        enum: ["no_issues", "has_findings"],
      },
      summary: {
        type: "string",
      },
      findings: {
        type: "array",
        items: {
          type: "object",
          additionalProperties: false,
          properties: {
            severity: {
              type: "string",
              enum: ["high", "medium", "low"],
            },
            path: {
              type: "string",
            },
            line_hint: {
              type: "string",
            },
            title: {
              type: "string",
            },
            body: {
              type: "string",
            },
          },
          required: ["severity", "path", "line_hint", "title", "body"],
        },
      },
    },
    required: ["verdict", "summary", "findings"],
  };
}

function extractOutputText(payload) {
  if (typeof payload.output_text === "string" && payload.output_text.trim()) {
    return payload.output_text;
  }

  if (!Array.isArray(payload.output)) {
    return "";
  }

  const textParts = [];

  for (const item of payload.output) {
    if (!Array.isArray(item.content)) {
      continue;
    }

    for (const contentItem of item.content) {
      if (typeof contentItem.text === "string") {
        textParts.push(contentItem.text);
      }
    }
  }

  return textParts.join("\n").trim();
}

function normalizeReview(review, maxFindings) {
  const findings = Array.isArray(review.findings)
    ? review.findings
        .slice(0, maxFindings)
        .map((finding) => ({
          severity: ["high", "medium", "low"].includes(finding.severity) ? finding.severity : "low",
          path: String(finding.path || "unknown"),
          lineHint: String(finding.line_hint || "n/a"),
          title: String(finding.title || "Untitled finding"),
          body: String(finding.body || "").trim(),
        }))
        .filter((finding) => finding.body)
    : [];
  const summary = String(review.summary || "").trim() || "No material issues were found in the reviewed diff.";

  return {
    verdict: findings.length > 0 ? "has_findings" : "no_issues",
    summary,
    findings,
  };
}

function formatCommentBody(review, selection, config) {
  const lines = [
    COMMENT_MARKER,
    "## AI PR Review",
    "",
    `**Summary** ${review.summary}`,
    "",
    "**Findings**",
  ];

  for (const finding of review.findings) {
    lines.push(
      `- [${finding.severity.toUpperCase()}] \`${finding.path}\` (${finding.lineHint}): ${finding.title}. ${finding.body}`,
    );
  }

  if (review.findings.length === 0) {
    lines.push("No material issues found in the reviewed diff.");
  }

  lines.push("");
  lines.push(
    `Reviewed ${selection.reviewableFiles.length} file(s); skipped ${selection.skippedFiles.length}. Model: \`${config.model}\`.`,
  );

  if (selection.skippedFiles.length > 0) {
    const skippedPreview = selection.skippedFiles
      .slice(0, 5)
      .map((file) => `\`${file.path}\` (${file.reason})`)
      .join(", ");
    lines.push(`Skipped examples: ${skippedPreview}`);
  }

  lines.push("_Best-effort review. Confirm findings before merging._");

  return lines.join("\n");
}

async function upsertPullRequestComment(config, pullNumber, body) {
  const comments = await githubRequest(
    config,
    `/repos/${config.owner}/${config.repo}/issues/${pullNumber}/comments?per_page=100`,
  );

  const existing = comments.find((comment) => typeof comment.body === "string" && comment.body.includes(COMMENT_MARKER));

  if (existing) {
    await githubRequest(config, `/repos/${config.owner}/${config.repo}/issues/comments/${existing.id}`, {
      method: "PATCH",
      body: { body },
    });
    return;
  }

  await githubRequest(config, `/repos/${config.owner}/${config.repo}/issues/${pullNumber}/comments`, {
    method: "POST",
    body: { body },
  });
}

async function githubRequest(config, path, options = {}) {
  const response = await fetch(`${GITHUB_API_URL}${path}`, {
    method: options.method || "GET",
    headers: {
      Accept: "application/vnd.github+json",
      Authorization: `Bearer ${config.githubToken}`,
      "Content-Type": "application/json",
      "X-GitHub-Api-Version": "2022-11-28",
      ...(options.headers || {}),
    },
    body: options.body ? JSON.stringify(options.body) : undefined,
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(`GitHub API request failed (${response.status}) for ${path}: ${errorText}`);
  }

  if (response.status === 204) {
    return null;
  }

  return response.json();
}

function truncateText(text, maxChars) {
  if (!text || maxChars <= 0) {
    return "";
  }

  if (text.length <= maxChars) {
    return text;
  }

  const suffix = "\n\n[truncated]";
  return `${text.slice(0, Math.max(0, maxChars - suffix.length))}${suffix}`;
}

function parsePositiveInteger(value, fallback) {
  const parsed = Number.parseInt(value || "", 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}

function requireEnv(name) {
  const value = process.env[name];

  if (!value) {
    throw new Error(`Missing required environment variable: ${name}`);
  }

  return value;
}
