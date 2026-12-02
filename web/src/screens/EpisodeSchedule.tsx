import { useEffect, useRef, useState } from 'preact/hooks'
import { type Episode, type TitleDetails, defaultScheduleSeason, formatFull, today } from '../core/models'
import { userMessage } from '../core/tmdb'
import { repository } from '../data/store'
import { ErrorBox, LoadingBox } from '../ui/components'
import { Icon } from '../ui/icons'

const seasonLabel = (season: number) => season === 0 ? 'Спецвыпуски' : `Сезон ${season}`

export function EpisodeSchedule({ details }: { details: TitleDetails }) {
  const [open, setOpen] = useState(false)
  const [selection, setSelection] = useState<number>()
  const cache = useRef(new Map<number, Episode[]>())
  const season = selection !== undefined && details.seasonNumbers.includes(selection) ? selection : defaultScheduleSeason(details)

  return (
    <details class="episode-schedule" onToggle={(event) => setOpen(event.currentTarget.open)}>
      <summary class="t-label">
        <Icon name="event" size={18} />
        <span>Расписание серий</span>
      </summary>
      {open && (season === undefined ? (
        <p class="episode-message t-body muted">TMDB пока не добавил сезоны</p>
      ) : (
        <div class="episode-schedule-body">
          {details.seasonNumbers.length === 1 ? (
            <div class="episode-season t-label">{seasonLabel(season)}</div>
          ) : (
            <div class="episode-season-control">
              <select
                class="episode-season-picker"
                aria-label="Сезон"
                value={season}
                onChange={(event) => setSelection(Number(event.currentTarget.value))}
              >
                {details.seasonNumbers.map((number) => <option key={number} value={number}>{seasonLabel(number)}</option>)}
              </select>
            </div>
          )}
          <SeasonEpisodes key={season} id={details.title.id} season={season} cache={cache.current} />
        </div>
      ))}
    </details>
  )
}

type Load = { state: 'loading' } | { state: 'error'; message: string } | { state: 'ok'; episodes: Episode[] }

function SeasonEpisodes({ id, season, cache }: { id: number; season: number; cache: Map<number, Episode[]> }) {
  const cached = cache.get(season)
  const [load, setLoad] = useState<Load>(() => cached ? { state: 'ok', episodes: cached } : { state: 'loading' })
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    if (cached) return
    const controller = new AbortController()
    repository.seasonEpisodes(id, season, controller.signal).then((episodes) => {
      if (controller.signal.aborted) return
      cache.set(season, episodes)
      setLoad({ state: 'ok', episodes })
    }).catch((error) => {
      if (!controller.signal.aborted) setLoad({ state: 'error', message: userMessage(error) })
    })
    return () => controller.abort()
  }, [id, season, attempt, cache, cached])

  if (load.state === 'loading') return <LoadingBox />
  if (load.state === 'error') {
    return <ErrorBox message={load.message} onRetry={() => {
      setLoad({ state: 'loading' })
      setAttempt((value) => value + 1)
    }} />
  }
  if (load.episodes.length === 0) return <p class="episode-message t-body muted">TMDB пока не добавил серии этого сезона</p>

  const now = today()
  return (
    <ol class="episode-list" role="list" aria-label="Серии">
      {load.episodes.map(({ number, name, date }) => (
        <li key={number}>
          <span class="episode-number" aria-label={`Серия ${number}`}>{number}</span>
          <span class="episode-name t-body">{name?.trim() || `Серия ${number}`}</span>
          {date ? (
            <time class={`episode-date t-small ${date >= now ? 'gold' : 'muted'}`} dateTime={date}>
              {date === now ? 'Сегодня · ' : ''}{formatFull(date)}
            </time>
          ) : (
            <span class="episode-date t-small muted">Дата пока неизвестна</span>
          )}
        </li>
      ))}
    </ol>
  )
}
