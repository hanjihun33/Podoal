import './App.css'

const readiness = [
  { area: 'Frontend', detail: 'React + TypeScript + Vite 준비 완료' },
  { area: 'Backend', detail: 'Spring Boot 기본 프로젝트 준비 완료' },
  { area: 'Infra', detail: '환경별 설정 구조 확장 가능한 상태' },
]

const nextActions = [
  '도메인 API 스펙 확정 및 엔드포인트 골격 작성',
  '좌석 선점/결제 흐름에 대한 상태 모델 정의',
  '프론트 라우팅 구조와 공통 레이아웃 분리',
]

function App() {
  return (
    <main className="landing">
      <section className="hero">
        <p className="eyebrow">PODOAL PROJECT</p>
        <h1>티켓팅의 성패를 가르는 좌석 선점 플랫폼</h1>
        <p className="description">
          포도알(Podoal)은 대규모 트래픽 상황에서도 안정적으로 좌석과 굿즈를 예약하기
          위한 팀 프로젝트입니다.
        </p>
      </section>

      <section className="panel-grid">
        <article className="panel">
          <h2>초기 세팅 상태</h2>
          <ul className="status-list">
            {readiness.map((item) => (
              <li key={item.area}>
                <strong>{item.area}</strong>
                <span>{item.detail}</span>
              </li>
            ))}
          </ul>
        </article>

        <article className="panel">
          <h2>다음 작업 우선순위</h2>
          <ol className="todo-list">
            {nextActions.map((step) => (
              <li key={step}>{step}</li>
            ))}
          </ol>
        </article>

        <article className="panel command-panel">
          <h2>개발 서버 실행</h2>
          <p>
            Frontend: <code>cd frontend && npm run dev</code>
          </p>
          <p>
            Backend: <code>cd backend/podoal && ./gradlew bootRun</code>
          </p>
        </article>
      </section>
    </main>
  )
}

export default App
