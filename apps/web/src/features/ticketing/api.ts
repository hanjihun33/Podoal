export type SeatStatus = 'AVAILABLE' | 'HELD' | 'SOLD'
export type HoldStatus = 'HELD'
export type ReservationStatus = 'CONFIRMED'

export type EventSummary = {
  eventId: string
  title: string
  venue: string
  startAt: string
  endAt: string | null
}

export type EventListResponse = {
  items: EventSummary[]
  nextCursor: string | null
}

export type Seat = {
  seatId: string
  section: string
  row: string
  number: number
  status: SeatStatus
  price: number
}

export type EventSeatListResponse = {
  eventId: string
  seats: Seat[]
}

export type HoldResponse = {
  holdId: string
  eventId: string
  seatIds: string[]
  userId: string
  status: HoldStatus
  expiresAt: string
  createdAt: string
}

export type ReservationResponse = {
  reservationId: string
  eventId: string
  seatIds: string[]
  userId: string
  status: ReservationStatus
  confirmedAt: string
}

type ErrorResponse = {
  code?: string
  message?: string
  traceId?: string | null
}

export class ApiError extends Error {
  status: number
  code?: string
  traceId?: string | null

  constructor(status: number, payload?: ErrorResponse) {
    super(payload?.message ?? `Request failed with status ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.code = payload?.code
    this.traceId = payload?.traceId
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`/api/v1${path}`, {
    ...init,
    headers: {
      Accept: 'application/json',
      ...(init?.headers ?? {}),
    },
  })

  if (!response.ok) {
    let payload: ErrorResponse | undefined

    try {
      payload = (await response.json()) as ErrorResponse
    } catch {
      payload = undefined
    }

    throw new ApiError(response.status, payload)
  }

  if (response.status === 204) {
    return undefined as T
  }

  return (await response.json()) as T
}

export async function listEvents() {
  return request<EventListResponse>('/events')
}

export async function listEventSeats(eventId: string) {
  return request<EventSeatListResponse>(`/events/${eventId}/seats`)
}

export async function createSeatHold(input: { eventId: string; seatIds: string[]; userId: string }) {
  return request<HoldResponse>('/reservations/holds', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': `hold-${crypto.randomUUID()}`,
    },
    body: JSON.stringify(input),
  })
}

export async function confirmSeatHold(holdId: string) {
  return request<ReservationResponse>(`/reservations/holds/${holdId}/confirm`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      paymentId: `payment-${crypto.randomUUID()}`,
    }),
  })
}

export async function cancelSeatHold(holdId: string) {
  return request<void>(`/reservations/holds/${holdId}`, {
    method: 'DELETE',
  })
}
