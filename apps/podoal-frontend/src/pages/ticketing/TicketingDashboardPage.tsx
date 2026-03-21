import { startTransition, useCallback, useEffect, useState } from 'react'
import './TicketingDashboardPage.css'
import {
  ApiError,
  cancelSeatHold,
  confirmSeatHold,
  createSeatHold,
  listEvents,
  listEventSeats,
  type EventSummary,
  type HoldResponse,
  type ReservationResponse,
  type Seat,
} from '../../features/ticketing/api'

const userIdPlaceholder = 'demo-user'

const dateTimeFormatter = new Intl.DateTimeFormat('ko-KR', {
  month: 'short',
  day: 'numeric',
  weekday: 'short',
  hour: '2-digit',
  minute: '2-digit',
})

const priceFormatter = new Intl.NumberFormat('ko-KR')

function formatDateTime(value: string) {
  return dateTimeFormatter.format(new Date(value))
}

function formatPrice(value: number) {
  return `${priceFormatter.format(value)}원`
}

function getErrorMessage(error: unknown) {
  if (error instanceof ApiError) {
    return error.message
  }

  if (error instanceof Error) {
    return error.message
  }

  return '요청을 처리하지 못했습니다.'
}

function TicketingDashboardPage() {
  const [events, setEvents] = useState<EventSummary[]>([])
  const [selectedEventId, setSelectedEventId] = useState('')
  const [seats, setSeats] = useState<Seat[]>([])
  const [selectedSeatIds, setSelectedSeatIds] = useState<string[]>([])
  const [userId, setUserId] = useState(userIdPlaceholder)
  const [activeHold, setActiveHold] = useState<HoldResponse | null>(null)
  const [reservation, setReservation] = useState<ReservationResponse | null>(null)
  const [statusMessage, setStatusMessage] = useState('로컬 백엔드와 연결해 공연과 좌석 상태를 확인하세요.')
  const [errorMessage, setErrorMessage] = useState<string | null>(null)
  const [loadingEvents, setLoadingEvents] = useState(false)
  const [loadingSeats, setLoadingSeats] = useState(false)
  const [actionPending, setActionPending] = useState<'hold' | 'confirm' | 'cancel' | null>(null)
  const [now, setNow] = useState(() => Date.now())

  const selectedEvent = events.find((event) => event.eventId === selectedEventId) ?? null
  const holdSecondsLeft = activeHold
    ? Math.max(0, Math.ceil((new Date(activeHold.expiresAt).getTime() - now) / 1000))
    : 0

  const availableSeatCount = seats.filter((seat) => seat.status === 'AVAILABLE').length
  const heldSeatCount = seats.filter((seat) => seat.status === 'HELD').length
  const soldSeatCount = seats.filter((seat) => seat.status === 'SOLD').length

  const refreshSeats = useCallback(async (eventId: string) => {
    setLoadingSeats(true)
    setErrorMessage(null)

    try {
      const response = await listEventSeats(eventId)
      setSeats(response.seats)
    } catch (error) {
      setErrorMessage(getErrorMessage(error))
    } finally {
      setLoadingSeats(false)
    }
  }, [])

  const refreshEvents = useCallback(async () => {
    setLoadingEvents(true)
    setErrorMessage(null)

    try {
      const response = await listEvents()
      setEvents(response.items)
      setSelectedEventId((current) => {
        if (current && response.items.some((item) => item.eventId === current)) {
          return current
        }

        return response.items[0]?.eventId ?? ''
      })
    } catch (error) {
      setErrorMessage(getErrorMessage(error))
    } finally {
      setLoadingEvents(false)
    }
  }, [])

  useEffect(() => {
    void refreshEvents()
  }, [refreshEvents])

  useEffect(() => {
    if (!selectedEventId) {
      setSeats([])
      return
    }

    void refreshSeats(selectedEventId)
  }, [refreshSeats, selectedEventId])

  useEffect(() => {
    if (!activeHold) {
      return
    }

    const intervalId = window.setInterval(() => {
      setNow(Date.now())
    }, 1000)

    return () => {
      window.clearInterval(intervalId)
    }
  }, [activeHold])

  useEffect(() => {
    if (!activeHold || holdSecondsLeft > 0) {
      return
    }

    setActiveHold(null)
    setSelectedSeatIds([])
    setReservation(null)
    setStatusMessage('선점 시간이 만료되어 좌석 상태를 다시 불러왔습니다.')
    void refreshSeats(activeHold.eventId)
  }, [activeHold, holdSecondsLeft, refreshSeats])

  function handleEventSelect(eventId: string) {
    if (activeHold) {
      setErrorMessage('선점된 좌석을 먼저 확정하거나 취소한 뒤 다른 공연으로 이동할 수 있습니다.')
      return
    }

    startTransition(() => {
      setSelectedEventId(eventId)
      setSelectedSeatIds([])
      setReservation(null)
      setStatusMessage('공연을 선택했습니다. 좌석을 고른 뒤 선점을 진행하세요.')
      setErrorMessage(null)
    })
  }

  function handleSeatToggle(seat: Seat) {
    if (activeHold) {
      setErrorMessage('이미 선점된 좌석이 있습니다. 먼저 확정하거나 취소하세요.')
      return
    }

    if (seat.status !== 'AVAILABLE') {
      setErrorMessage('선택 가능한 좌석만 고를 수 있습니다.')
      return
    }

    if (selectedSeatIds.includes(seat.seatId)) {
      setSelectedSeatIds(selectedSeatIds.filter((seatId) => seatId !== seat.seatId))
      setErrorMessage(null)
      return
    }

    if (selectedSeatIds.length >= 4) {
      setErrorMessage('한 번에 최대 4좌석까지 선점할 수 있습니다.')
      return
    }

    setSelectedSeatIds([...selectedSeatIds, seat.seatId])
    setErrorMessage(null)
  }

  async function handleCreateHold() {
    if (!selectedEventId) {
      setErrorMessage('공연을 먼저 선택하세요.')
      return
    }

    if (!userId.trim()) {
      setErrorMessage('사용자 ID를 입력하세요.')
      return
    }

    if (selectedSeatIds.length === 0) {
      setErrorMessage('선점할 좌석을 먼저 선택하세요.')
      return
    }

    setActionPending('hold')
    setErrorMessage(null)

    try {
      const hold = await createSeatHold({
        eventId: selectedEventId,
        seatIds: selectedSeatIds,
        userId: userId.trim(),
      })
      const secondsUntilExpiration = Math.max(
        0,
        Math.ceil((new Date(hold.expiresAt).getTime() - Date.now()) / 1000),
      )

      setNow(Date.now())
      setActiveHold(hold)
      setReservation(null)
      setSelectedSeatIds(hold.seatIds)
      setStatusMessage(`좌석 선점이 완료되었습니다. ${hold.userId} 기준으로 ${secondsUntilExpiration}초 안에 확정하세요.`)
      await refreshSeats(hold.eventId)
    } catch (error) {
      setErrorMessage(getErrorMessage(error))
      await refreshSeats(selectedEventId)
    } finally {
      setActionPending(null)
    }
  }

  async function handleConfirmHold() {
    if (!activeHold) {
      return
    }

    setActionPending('confirm')
    setErrorMessage(null)

    try {
      const confirmedReservation = await confirmSeatHold(activeHold.holdId)
      setReservation(confirmedReservation)
      setActiveHold(null)
      setSelectedSeatIds([])
      setStatusMessage('예약이 확정되었습니다. 좌석 상태가 SOLD로 반영되었습니다.')
      await refreshSeats(confirmedReservation.eventId)
    } catch (error) {
      setErrorMessage(getErrorMessage(error))
      setActiveHold(null)
      setSelectedSeatIds([])
      await refreshSeats(selectedEventId)
    } finally {
      setActionPending(null)
    }
  }

  async function handleCancelHold() {
    if (!activeHold) {
      return
    }

    setActionPending('cancel')
    setErrorMessage(null)

    try {
      await cancelSeatHold(activeHold.holdId)
      const eventId = activeHold.eventId
      setActiveHold(null)
      setReservation(null)
      setSelectedSeatIds([])
      setStatusMessage('선점을 취소했습니다. 좌석이 다시 AVAILABLE 상태로 돌아갔습니다.')
      await refreshSeats(eventId)
    } catch (error) {
      setErrorMessage(getErrorMessage(error))
      await refreshSeats(selectedEventId)
    } finally {
      setActionPending(null)
    }
  }

  return (
    <main className="app-shell">
      <section className="hero">
        <p className="eyebrow">LOCAL CONNECTED DEMO</p>
        <h1>프론트와 백엔드를 로컬에서 바로 검증하는 티켓팅 데모</h1>
        <p className="description">
          현재 화면은 `apps/podoal-frontend`에서 `/api/v1`로 호출하고, Vite 프록시를 통해
          `apps/podoal-backend` 로컬 서버와 연결됩니다. 공연 조회, 좌석 조회, 선점, 확정, 취소 흐름을
          한 화면에서 테스트할 수 있습니다.
        </p>
      </section>

      <section className="dashboard-grid">
        <article className="panel event-panel">
          <div className="panel-header">
            <div>
              <p className="panel-kicker">Events</p>
              <h2>공연 선택</h2>
            </div>
            <button
              className="ghost-button"
              onClick={() => void refreshEvents()}
              disabled={loadingEvents || actionPending !== null}
              type="button"
            >
              {loadingEvents ? '불러오는 중...' : '새로고침'}
            </button>
          </div>

          <div className="event-list">
            {events.map((event) => (
              <button
                key={event.eventId}
                className={`event-card ${event.eventId === selectedEventId ? 'is-selected' : ''}`}
                onClick={() => handleEventSelect(event.eventId)}
                type="button"
              >
                <span className="event-date">{formatDateTime(event.startAt)}</span>
                <strong>{event.title}</strong>
                <span>{event.venue}</span>
              </button>
            ))}

            {!loadingEvents && events.length === 0 && (
              <div className="empty-state">로컬 이벤트 데이터가 없습니다.</div>
            )}
          </div>
        </article>

        <article className="panel seat-panel">
          <div className="panel-header">
            <div>
              <p className="panel-kicker">Seats</p>
              <h2>{selectedEvent?.title ?? '좌석 현황'}</h2>
            </div>
            <button
              className="ghost-button"
              onClick={() => selectedEventId && void refreshSeats(selectedEventId)}
              disabled={!selectedEventId || loadingSeats || actionPending !== null}
              type="button"
            >
              {loadingSeats ? '동기화 중...' : '좌석 동기화'}
            </button>
          </div>

          <div className="seat-stats">
            <div>
              <span>AVAILABLE</span>
              <strong>{availableSeatCount}</strong>
            </div>
            <div>
              <span>HELD</span>
              <strong>{heldSeatCount}</strong>
            </div>
            <div>
              <span>SOLD</span>
              <strong>{soldSeatCount}</strong>
            </div>
          </div>

          <div className="seat-grid">
            {seats.map((seat) => {
              const isSelected = selectedSeatIds.includes(seat.seatId)

              return (
                <button
                  key={seat.seatId}
                  className={`seat-tile status-${seat.status.toLowerCase()} ${isSelected ? 'is-selected' : ''}`}
                  onClick={() => handleSeatToggle(seat)}
                  type="button"
                >
                  <span className="seat-label">
                    {seat.section}-{seat.row}{seat.number}
                  </span>
                  <strong>{formatPrice(seat.price)}</strong>
                  <span className="seat-status">{seat.status}</span>
                </button>
              )
            })}

            {!loadingSeats && seats.length === 0 && (
              <div className="empty-state">공연을 선택하면 좌석 상태가 표시됩니다.</div>
            )}
          </div>
        </article>

        <article className="panel action-panel">
          <div className="panel-header">
            <div>
              <p className="panel-kicker">Flow</p>
              <h2>선점 및 확정</h2>
            </div>
            <span className="connection-pill">Frontend ↔ Backend</span>
          </div>

          <label className="field">
            <span>사용자 ID</span>
            <input
              value={userId}
              onChange={(event) => setUserId(event.target.value)}
              placeholder={userIdPlaceholder}
            />
          </label>

          <div className="selection-box">
            <div>
              <span className="selection-label">선택한 좌석</span>
              <strong>{selectedSeatIds.length}석</strong>
            </div>
            <p>
              {selectedSeatIds.length > 0
                ? seats
                    .filter((seat) => selectedSeatIds.includes(seat.seatId))
                    .map((seat) => `${seat.section}-${seat.row}${seat.number}`)
                    .join(', ')
                : '아직 선택된 좌석이 없습니다.'}
            </p>
          </div>

          <div className="action-row">
            <button
              className="primary-button"
              disabled={actionPending !== null || !!activeHold || selectedSeatIds.length === 0}
              onClick={() => void handleCreateHold()}
              type="button"
            >
              {actionPending === 'hold' ? '선점 중...' : '좌석 선점'}
            </button>
            <button
              className="secondary-button"
              disabled={actionPending !== null || !activeHold}
              onClick={() => void handleConfirmHold()}
              type="button"
            >
              {actionPending === 'confirm' ? '확정 중...' : '선점 확정'}
            </button>
            <button
              className="ghost-button danger"
              disabled={actionPending !== null || !activeHold}
              onClick={() => void handleCancelHold()}
              type="button"
            >
              {actionPending === 'cancel' ? '취소 중...' : '선점 취소'}
            </button>
          </div>

          {activeHold && (
            <div className="info-card hold-card">
              <h3>활성 선점</h3>
              <p>holdId: {activeHold.holdId}</p>
              <p>userId: {activeHold.userId}</p>
              <p>만료까지 {holdSecondsLeft}초</p>
            </div>
          )}

          {reservation && (
            <div className="info-card reservation-card">
              <h3>최종 확정</h3>
              <p>reservationId: {reservation.reservationId}</p>
              <p>confirmedAt: {formatDateTime(reservation.confirmedAt)}</p>
            </div>
          )}

          <div className="message-stack">
            <div className="message success">{statusMessage}</div>
            {errorMessage && <div className="message error">{errorMessage}</div>}
          </div>

          <div className="runbook">
            <h3>로컬 실행 순서</h3>
            <ol>
              <li>`cd apps/podoal-backend && ./gradlew bootRun --args='--spring.profiles.active=local'`</li>
              <li>`cd apps/podoal-frontend && npm run dev`</li>
              <li>이 화면에서 공연 선택 후 좌석 선점과 확정을 테스트</li>
            </ol>
          </div>
        </article>
      </section>
    </main>
  )
}

export default TicketingDashboardPage
