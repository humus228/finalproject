import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import api from '../api'
import { useAuth } from '../auth'

export default function TeacherHome() {
  const { user, logout, isTeacher, isAdmin } = useAuth()
  const [subjects, setSubjects] = useState([])
  const [details, setDetails] = useState({})
  const [openSubject, setOpenSubject] = useState(() => new Set())
  const [err, setErr] = useState('')
  const [loading, setLoading] = useState(true)

  const loadSubjects = useCallback(() => {
    return api
      .get('/subjects')
      .then((r) => setSubjects(r.data))
      .catch(() => setErr('Не удалось загрузить предметы'))
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    loadSubjects()
  }, [loadSubjects])

  const loadSubject = useCallback(
    (subjectId) => {
      return api.get(`/subjects/${subjectId}`).then((r) => {
        setDetails((d) => ({ ...d, [subjectId]: r.data }))
        return r.data
      })
    },
    []
  )

  const toggleSubject = (id) => {
    setOpenSubject((prev) => {
      const next = new Set(prev)
      if (next.has(id)) {
        next.delete(id)
      } else {
        next.add(id)
        loadSubject(id)
      }
      return next
    })
  }

  const refreshSubject = async (subjectId) => {
    const data = await loadSubject(subjectId)
    setSubjects((prev) =>
      prev.map((s) => (s.id === subjectId ? { ...s, topicCount: data.topics?.length ?? 0 } : s))
    )
  }

  if (!isTeacher) {
    return <Navigate to="/" replace />
  }

  return (
    <>
      <header className="topbar">
        <Link className="brand" to="/teacher">
          Кабинет учителя
        </Link>
        <Link className="btn btn-ghost" to="/teacher/content" style={{ marginLeft: '0.75rem' }}>
          Контент
        </Link>
        <div className="topbar-actions">
          <span className="muted">
            {user.displayName} <span className="badge">{user.role}</span>
          </span>
          {isAdmin && (
            <Link className="btn btn-ghost" to="/admin">
              Админка
            </Link>
          )}
          <Link className="btn btn-ghost" to="/teacher">
            Кабинет
          </Link>
          <Link className="btn btn-ghost" to="/">
            К ученику
          </Link>
          <button type="button" className="btn btn-ghost" onClick={logout}>
            Выйти
          </button>
        </div>
      </header>
      <div className="container">
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '1rem', flexWrap: 'wrap' }}>
          <h1 style={{ marginTop: 0, marginBottom: 0 }}>Предметы и задания</h1>
        </div>
        <p className="muted" style={{ marginTop: '0.5rem' }}>
          Добавляйте предметы, темы и подтемы. В подтеме — задачи для учеников.
        </p>

        <AddSubjectForm
          onCreated={(row) => {
            setSubjects((prev) => [...prev, row].sort((a, b) => a.sortOrder - b.sortOrder))
            setErr('')
          }}
          onError={setErr}
        />

        {err && <p className="error">{err}</p>}
        {loading && <p className="muted">Загрузка…</p>}

        {!loading && subjects.length === 0 && (
          <p className="muted">Пока нет предметов. Создайте первый выше.</p>
        )}

        {subjects.map((s) => (
          <div key={s.id} className="subject-block card" style={{ marginBottom: '1rem' }}>
            <button
              type="button"
              className="subject-block-head"
              onClick={() => toggleSubject(s.id)}
              aria-expanded={openSubject.has(s.id)}
            >
              <span className="subject-chevron">{openSubject.has(s.id) ? '▼' : '▶'}</span>
              <span className="subject-title">{s.name}</span>
              <span className="muted" style={{ fontWeight: 400 }}>
                ({s.topicCount} {s.topicCount === 1 ? 'тема' : 'тем'})
              </span>
            </button>

            {openSubject.has(s.id) && (
              <div className="subject-body">
                {!details[s.id] && <p className="muted">Загрузка тем…</p>}
                {details[s.id]?.topics?.map((topic, ti) => (
                  <div key={topic.id} className="topic-in-subject">
                    <h3 className="topic-in-subject-title">
                      {ti + 1}. {topic.name}
                    </h3>
                    <ul className="teacher-subtopic-list">
                      {topic.subtopics?.map((sub) => (
                        <li key={sub.id}>
                          <Link to={`/teacher/subtopic/${sub.id}`}>
                            {sub.name}
                            <span className="muted"> · {sub.taskCount} зад.</span>
                          </Link>
                        </li>
                      ))}
                      {topic.subtopics?.length === 0 && (
                        <li className="muted" style={{ listStyle: 'none' }}>
                          Нет подтем
                        </li>
                      )}
                    </ul>
                    <AddSubtopicForm
                      topicId={topic.id}
                      onAdded={() => refreshSubject(s.id)}
                    />
                  </div>
                ))}
                {details[s.id] && (
                  <AddTopicForm subjectId={s.id} onAdded={() => refreshSubject(s.id)} />
                )}
              </div>
            )}
          </div>
        ))}
      </div>
    </>
  )
}

function AddSubjectForm({ onCreated, onError }) {
  const [name, setName] = useState('')
  const [slug, setSlug] = useState('')
  const [busy, setBusy] = useState(false)
  const [localErr, setLocalErr] = useState('')

  const submit = async (e) => {
    e.preventDefault()
    setLocalErr('')
    onError('')
    setBusy(true)
    try {
      const { data } = await api.post('/teacher/subjects', {
        name: name.trim(),
        slug: slug.trim() || undefined
      })
      onCreated(data)
      setName('')
      setSlug('')
    } catch (ex) {
      const msg = ex.response?.data?.error || 'Не удалось создать предмет'
      setLocalErr(msg)
      onError(msg)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="card" style={{ marginTop: '1rem', marginBottom: '1.5rem' }}>
      <h2 style={{ marginTop: 0, fontSize: '1.1rem' }}>Добавить предмет</h2>
      <form onSubmit={submit} className="grid-2">
        <div className="field" style={{ marginBottom: 0 }}>
          <label>Название</label>
          <input value={name} onChange={(e) => setName(e.target.value)} required placeholder="Например, Математика" />
        </div>
        <div className="field" style={{ marginBottom: 0 }}>
          <label>Slug (необязательно)</label>
          <input value={slug} onChange={(e) => setSlug(e.target.value)} placeholder="math" />
        </div>
        {localErr && (
          <p className="error" style={{ gridColumn: '1 / -1' }}>
            {localErr}
          </p>
        )}
        <div style={{ gridColumn: '1 / -1' }}>
          <button className="btn btn-primary" type="submit" disabled={busy}>
            {busy ? 'Создаём…' : 'Добавить предмет'}
          </button>
        </div>
      </form>
    </div>
  )
}

function AddTopicForm({ subjectId, onAdded }) {
  const [name, setName] = useState('')
  const [slug, setSlug] = useState('')
  const [busy, setBusy] = useState(false)
  const [err, setErr] = useState('')

  const submit = async (e) => {
    e.preventDefault()
    setErr('')
    setBusy(true)
    try {
      await api.post(`/teacher/subjects/${subjectId}/topics`, {
        name: name.trim(),
        slug: slug.trim() || undefined
      })
      setName('')
      setSlug('')
      await onAdded()
    } catch (ex) {
      setErr(ex.response?.data?.error || 'Не удалось создать тему')
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="teacher-inline-form card" style={{ marginTop: '1rem' }}>
      <div className="muted" style={{ fontSize: '0.85rem', marginBottom: '0.5rem' }}>
        Новая тема
      </div>
      <div className="grid-2">
        <div className="field" style={{ marginBottom: 0 }}>
          <label>Название темы</label>
          <input value={name} onChange={(e) => setName(e.target.value)} required />
        </div>
        <div className="field" style={{ marginBottom: 0 }}>
          <label>Slug</label>
          <input value={slug} onChange={(e) => setSlug(e.target.value)} />
        </div>
      </div>
      {err && <p className="error">{err}</p>}
      <button className="btn btn-primary" type="submit" disabled={busy} style={{ marginTop: '0.5rem' }}>
        Добавить тему
      </button>
    </form>
  )
}

function AddSubtopicForm({ topicId, onAdded }) {
  const [name, setName] = useState('')
  const [busy, setBusy] = useState(false)
  const [err, setErr] = useState('')

  const submit = async (e) => {
    e.preventDefault()
    if (!name.trim()) return
    setErr('')
    setBusy(true)
    try {
      await api.post(`/teacher/topics/${topicId}/subtopics`, { name: name.trim() })
      setName('')
      await onAdded()
    } catch (ex) {
      setErr(ex.response?.data?.error || 'Не удалось создать подтему')
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="teacher-inline-form" style={{ marginTop: '0.75rem' }}>
      <div className="muted" style={{ fontSize: '0.85rem', marginBottom: '0.35rem' }}>
        Новая подтема
      </div>
      <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
        <input
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="Название подтемы"
          style={{ flex: '1 1 200px' }}
        />
        <button className="btn btn-primary" type="submit" disabled={busy}>
          {busy ? '…' : 'Добавить подтему'}
        </button>
      </div>
      {err && <p className="error">{err}</p>}
    </form>
  )
}
