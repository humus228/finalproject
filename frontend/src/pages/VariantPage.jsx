import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import api from '../api'
import { useAuth } from '../auth'

const ALLOC_KEY = 'egeVariantAllocations'
const TASKS_KEY = 'egeVariantTasks'
const ASSIGNMENT_KEY = 'egeAssignmentId'

export default function VariantPage() {
  const { user, logout } = useAuth()
  const nav = useNavigate()

  // Читаем настройки варианта из sessionStorage
  const allocations = useMemo(() => {
    try {
      return JSON.parse(sessionStorage.getItem(ALLOC_KEY) || '[]')
    } catch {
      return []
    }
  }, [])

  const assignmentId = useMemo(() => {
    const raw = sessionStorage.getItem(ASSIGNMENT_KEY)
    return raw ? Number(raw) : null
  }, [])

  const subtopicIds = useMemo(
    () => allocations.map((a) => a.subtopicId),
    [allocations]
  )

  const [tasks, setTasks] = useState([])
  const [answers, setAnswers] = useState({})
  const [result, setResult] = useState(null)
  const [err, setErr] = useState('')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    const cachedTasks = sessionStorage.getItem(TASKS_KEY)
    if (cachedTasks) {
      try {
        setTasks(JSON.parse(cachedTasks))
        setAnswers({})
        setResult(null)
        sessionStorage.removeItem(TASKS_KEY)
      } catch {
        setErr('Не удалось загрузить вариант')
      } finally {
        setLoading(false)
      }
      return
    }

    if (allocations.length === 0) {
      setErr('Не выбраны подтемы. Вернитесь и выберите задания.')
      setLoading(false)
      return
    }
    api
      .post('/variant/build', { allocations })
      .then((r) => {
        setTasks(r.data.tasks)
        setAnswers({})
        setResult(null)
      })
      .catch((ex) => {
        setErr(ex.response?.data?.error || 'Не удалось собрать вариант')
      })
      .finally(() => setLoading(false))
  }, []) // eslint-disable-line react-hooks/exhaustive-deps

  const setMc = (taskId, idx) => {
    setAnswers((a) => ({ ...a, [taskId]: { selectedIndex: idx } }))
  }

  const setText = (taskId, text) => {
    setAnswers((a) => ({ ...a, [taskId]: { textAnswer: text } }))
  }

  const submit = async () => {
    setErr('')
    const list = tasks.map((t) => {
      const a = answers[t.id] || {}
      return {
        taskId: t.id,
        selectedIndex: t.type === 'MULTIPLE_CHOICE' ? (a.selectedIndex ?? null) : null,
        textAnswer: t.type === 'TEXT' ? (a.textAnswer ?? '') : null,
      }
    })
    try {
      const submitUrl = assignmentId
        ? `/student/assignments/${assignmentId}/submit`
        : '/variant/submit'
      const { data } = await api.post(submitUrl, { answers: list })
      setResult(data)

      if (!assignmentId) {
        setSaving(true)
        try {
          const resultByTask = Object.fromEntries(data.results.map((r) => [r.taskId, r.correct]))
          const bySubtopic = {}
          tasks.forEach((t) => {
            if (!bySubtopic[t.subtopicId]) bySubtopic[t.subtopicId] = []
            bySubtopic[t.subtopicId].push(Boolean(resultByTask[t.id]))
          })
          const subtopicResults = Object.entries(bySubtopic).map(([subtopicId, vals]) => ({
            subtopicId: Number(subtopicId),
            correct: vals.some(Boolean),
          }))
          await api.post('/stats/results', {
            correctCount: data.correctCount,
            totalCount: data.total,
            subtopicIds,
            subtopicResults,
          })
        } catch {
          // Не блокируем пользователя если статистика не сохранилась
        } finally {
          setSaving(false)
        }
      }
    } catch (ex) {
      setErr(ex.response?.data?.error || 'Ошибка проверки')
    }
  }

  const byId = result ? Object.fromEntries(result.results.map((r) => [r.taskId, r])) : {}

  return (
    <>
      <header className="topbar">
        <Link className="brand" to="/">
          Кабинет ученика
        </Link>
        <div className="topbar-actions">
          <span className="muted">{user.displayName}</span>
          <Link className="btn btn-ghost" to="/practice">
            Тренировка
          </Link>
          <button type="button" className="btn btn-ghost" onClick={logout}>
            Выйти
          </button>
        </div>
      </header>

      <div className="container">
        <p>
          <Link to={assignmentId ? '/' : '/practice'}>
            {assignmentId ? '← К заданиям' : '← К выбору тем'}
          </Link>
        </p>
        {assignmentId && (
          <p className="muted" style={{ marginTop: 0 }}>
            Задание от учителя
          </p>
        )}

        {loading && <p className="muted">Собираем вариант…</p>}
        {err && <p className="error">{err}</p>}
        {!loading && tasks.length === 0 && !err && <p className="muted">Нет заданий</p>}

        {tasks.map((t, i) => (
          <div key={t.id} className="task-block">
            <div className="task-q">
              <span className="muted" style={{ marginRight: '0.35rem' }}>
                {i + 1}.
              </span>
              {t.questionText}
            </div>
            <div className="muted" style={{ marginBottom: '0.5rem' }}>
              {t.topicName} → {t.subtopicName}
            </div>

            {t.type === 'MULTIPLE_CHOICE' && (
              <div className="options">
                {t.options.map((o) => (
                  <label key={o.orderIndex} className="option-row">
                    <input
                      type="radio"
                      name={`t-${t.id}`}
                      checked={(answers[t.id]?.selectedIndex ?? null) === o.orderIndex}
                      onChange={() => setMc(t.id, o.orderIndex)}
                      disabled={!!result}
                    />
                    <span>{o.optionText}</span>
                  </label>
                ))}
              </div>
            )}

            {t.type === 'TEXT' && (
              <input
                style={{ width: '100%', maxWidth: 420 }}
                placeholder="Ваш ответ"
                value={answers[t.id]?.textAnswer ?? ''}
                onChange={(e) => setText(t.id, e.target.value)}
                disabled={!!result}
              />
            )}

            {result && byId[t.id] && (
              <p style={{ marginTop: '0.75rem' }}>
                <span className={`badge ${byId[t.id].correct ? 'ok' : 'bad'}`}>
                  {byId[t.id].correct ? 'Верно' : 'Неверно'}
                </span>
                {byId[t.id].explanation && (
                  <span className="muted" style={{ marginLeft: '0.5rem' }}>
                    {byId[t.id].explanation}
                  </span>
                )}
              </p>
            )}
          </div>
        ))}

        {tasks.length > 0 && !result && (
          <button type="button" className="btn btn-primary" onClick={submit}>
            Проверить вариант
          </button>
        )}

        {result && (
          <div className="card" style={{ marginTop: '1rem' }}>
            <h2 style={{ marginTop: 0 }}>Результат</h2>
            <p>
              Правильно: <strong>{result.correctCount}</strong> из <strong>{result.total}</strong>{' '}
              <span className="muted">
                ({Math.round((100 * result.correctCount) / result.total)}%)
              </span>
            </p>
            {saving && (
              <p className="muted" style={{ fontSize: '0.85rem' }}>
                Сохраняем результат…
              </p>
            )}
            <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
              <Link
                className="btn btn-primary"
                to="/"
                onClick={() => sessionStorage.removeItem(ASSIGNMENT_KEY)}
              >
                {assignmentId ? 'К заданиям' : 'В кабинет'}
              </Link>
              {!assignmentId && (
                <Link className="btn btn-ghost" to="/practice">
                  Ещё вариант
                </Link>
              )}
            </div>
          </div>
        )}
      </div>
    </>
  )
}
