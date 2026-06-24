import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import api from '../api'
import { useAuth } from '../auth'

const TABS = [
  { id: 'groups', label: 'Мои группы' },
  { id: 'assign', label: 'Задания' },
  { id: 'stats', label: 'Статистика' },
  { id: 'newassign', label: 'Назначить задание' },
]

function topicKey(name) {
  const m = String(name || '').match(/5\.\d+/)
  return m ? m[0] : name
}

function parseLevel(name) {
  if (name.includes('[В]')) return 'В'
  if (name.includes('[У]')) return 'У'
  if (name.includes('[З]')) return 'З'
  return null
}

function fmtDate(iso) {
  if (!iso) return 'без срока'
  try {
    return new Date(iso).toLocaleDateString('ru-RU', { day: 'numeric', month: 'long' })
  } catch {
    return iso
  }
}

function initials(name) {
  const parts = String(name || '?').trim().split(/\s+/)
  if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase()
  return (parts[0]?.[0] || '?').toUpperCase()
}

function pctBadgeClass(pct) {
  if (pct == null) return 'tc-badge-gray'
  if (pct >= 80) return 'tc-badge-green'
  if (pct >= 50) return 'tc-badge-amber'
  return 'tc-badge-red'
}

function heatClass(code) {
  if (code === 'g') return 'tc-hg'
  if (code === 'a') return 'tc-ha'
  if (code === 'r') return 'tc-hr'
  return 'tc-hx'
}

export default function TeacherCabinet() {
  const { user, logout, isTeacher } = useAuth()
  const [tab, setTab] = useState('groups')
  const [err, setErr] = useState('')
  const [busy, setBusy] = useState(false)

  const [overview, setOverview] = useState(null)
  const [groups, setGroups] = useState([])
  const [selectedGroupId, setSelectedGroupId] = useState(null)
  const [groupDetail, setGroupDetail] = useState(null)

  const [assignments, setAssignments] = useState([])
  const [statsMode, setStatsMode] = useState('assignment')
  const [statsAssignmentId, setStatsAssignmentId] = useState('')
  const [statsGroupId, setStatsGroupId] = useState('')
  const [stats, setStats] = useState(null)
  const [cellDetail, setCellDetail] = useState(null)

  const [subjectDetail, setSubjectDetail] = useState(null)
  const [newTitle, setNewTitle] = useState('')
  const [newGroupId, setNewGroupId] = useState('')
  const [newDeadline, setNewDeadline] = useState('')
  const [selectedTopicIds, setSelectedTopicIds] = useState(() => new Set())
  const [selectedSubtopicIds, setSelectedSubtopicIds] = useState(() => new Set())

  const [newGroupName, setNewGroupName] = useState('')
  const [showNewGroup, setShowNewGroup] = useState(false)

  const loadOverview = useCallback(async () => {
    const { data } = await api.get('/teacher/cabinet/overview')
    setOverview(data)
  }, [])

  const loadGroups = useCallback(async () => {
    const { data } = await api.get('/teacher/cabinet/groups')
    setGroups(data)
    setSelectedGroupId((prev) => {
      if (prev && data.some((g) => g.id === prev)) return prev
      return data[0]?.id ?? null
    })
    setStatsGroupId((prev) => {
      if (prev && data.some((g) => String(g.id) === String(prev))) return prev
      return data[0] ? String(data[0].id) : ''
    })
  }, [])

  const loadAssignments = useCallback(async () => {
    const { data } = await api.get('/teacher/cabinet/assignments')
    setAssignments(data)
    setStatsAssignmentId((prev) => {
      if (prev && data.some((a) => String(a.id) === String(prev))) return prev
      return data[0] ? String(data[0].id) : ''
    })
  }, [])

  const refreshAll = useCallback(async () => {
    setErr('')
    try {
      await Promise.all([loadOverview(), loadGroups(), loadAssignments()])
    } catch {
      setErr('Не удалось загрузить данные кабинета')
    }
  }, [loadOverview, loadGroups, loadAssignments])

  useEffect(() => {
    refreshAll()
  }, [refreshAll])

  useEffect(() => {
    if (!selectedGroupId) {
      setGroupDetail(null)
      return
    }
    api
      .get(`/teacher/cabinet/groups/${selectedGroupId}`)
      .then((r) => setGroupDetail(r.data))
      .catch(() => setGroupDetail(null))
  }, [selectedGroupId])

  useEffect(() => {
    setCellDetail(null)
    if (statsMode === 'assignment') {
      if (!statsAssignmentId) {
        setStats(null)
        return
      }
      api
        .get(`/teacher/cabinet/assignments/${statsAssignmentId}/stats`)
        .then((r) => setStats(r.data))
        .catch(() => setStats(null))
      return
    }
    if (!statsGroupId) {
      setStats(null)
      return
    }
    api
      .get(`/teacher/cabinet/groups/${statsGroupId}/stats/general`)
      .then((r) => setStats(r.data))
      .catch(() => setStats(null))
  }, [statsMode, statsAssignmentId, statsGroupId])

  useEffect(() => {
    if (tab !== 'newassign' || subjectDetail) return
    api
      .get('/subjects')
      .then((r) => {
        const list = r.data || []
        const subj = list.find((s) => /обществ/i.test(s.name)) || list[0]
        if (!subj) return null
        return api.get(`/subjects/${subj.id}`)
      })
      .then((r) => {
        if (r?.data) setSubjectDetail(r.data)
      })
      .catch(() => setErr('Не удалось загрузить темы для назначения'))
  }, [tab, subjectDetail])

  useEffect(() => {
    if (groups.length && !newGroupId) {
      setNewGroupId(String(groups[0].id))
    }
  }, [groups, newGroupId])

  const activeAssignments = useMemo(
    () => assignments.filter((a) => a.status === 'ACTIVE'),
    [assignments]
  )
  const completedAssignments = useMemo(
    () => assignments.filter((a) => a.status === 'COMPLETED'),
    [assignments]
  )

  const visibleTopics = useMemo(() => {
    return subjectDetail?.topics?.filter((t) => t.subtopics?.some((s) => s.taskCount > 0)) ?? []
  }, [subjectDetail])

  const toggleTopic = (topicId) => {
    setSelectedTopicIds((prev) => {
      const n = new Set(prev)
      if (n.has(topicId)) n.delete(topicId)
      else n.add(topicId)
      return n
    })
  }

  const toggleSubtopic = (subtopicId) => {
    setSelectedSubtopicIds((prev) => {
      const n = new Set(prev)
      if (n.has(subtopicId)) n.delete(subtopicId)
      else n.add(subtopicId)
      return n
    })
  }

  const selectAllInTopic = (topic) => {
    const ids = topic.subtopics.filter((s) => s.taskCount > 0).map((s) => s.id)
    setSelectedSubtopicIds((prev) => {
      const n = new Set(prev)
      ids.forEach((id) => n.add(id))
      return n
    })
  }

  const createGroup = async () => {
    const name = newGroupName.trim()
    if (!name) {
      setErr('Введите название группы')
      return
    }
    setBusy(true)
    setErr('')
    try {
      await api.post('/teacher/cabinet/groups', { name })
      setNewGroupName('')
      setShowNewGroup(false)
      await refreshAll()
    } catch (ex) {
      setErr(ex.response?.data?.error || 'Не удалось создать группу')
    } finally {
      setBusy(false)
    }
  }

  const copyCode = (code) => {
    navigator.clipboard?.writeText(code).catch(() => {})
  }

  const createAssignment = async () => {
    const title = newTitle.trim()
    if (!title) {
      setErr('Введите название задания')
      return
    }
    if (!newGroupId) {
      setErr('Выберите группу')
      return
    }
    const subtopicIds = [...selectedSubtopicIds]
    if (subtopicIds.length === 0) {
      setErr('Выберите хотя бы одну подтему')
      return
    }
    setBusy(true)
    setErr('')
    try {
      await api.post('/teacher/cabinet/assignments', {
        title,
        groupId: Number(newGroupId),
        deadline: newDeadline || null,
        subtopicIds,
      })
      setNewTitle('')
      setNewDeadline('')
      setSelectedTopicIds(new Set())
      setSelectedSubtopicIds(new Set())
      await refreshAll()
      setTab('assign')
    } catch (ex) {
      setErr(ex.response?.data?.error || 'Не удалось назначить задание')
    } finally {
      setBusy(false)
    }
  }

  const completeAssignment = async (id) => {
    setBusy(true)
    setErr('')
    try {
      await api.post(`/teacher/cabinet/assignments/${id}/complete`)
      await refreshAll()
    } catch (ex) {
      setErr(ex.response?.data?.error || 'Не удалось завершить задание')
    } finally {
      setBusy(false)
    }
  }

  if (!isTeacher) {
    return <Navigate to="/" replace />
  }

  const statsMetrics = stats
    ? {
        avg: stats.avgPercent,
        mastered: stats.students.filter((s) => s.completed && s.percent >= 80).length,
        critical: stats.students.filter((s) => s.completed && s.percent != null && s.percent < 50).length,
      }
    : null

  return (
    <>
      <header className="topbar">
        <Link className="brand" to="/teacher">
          Кабинет учителя
        </Link>
        <div className="topbar-actions">
          <span className="muted">
            {user.displayName} <span className="badge">{user.role}</span>
          </span>
          <Link className="btn btn-ghost" to="/teacher/content">
            Контент
          </Link>
          <Link className="btn btn-ghost" to="/">
            К ученику
          </Link>
          <button type="button" className="btn btn-ghost" onClick={logout}>
            Выйти
          </button>
        </div>
      </header>

      <div className="container tc-cabinet">
        <nav className="tc-nav" aria-label="Разделы кабинета">
          {TABS.map((t) => (
            <button
              key={t.id}
              type="button"
              className={`tc-nav-btn${tab === t.id ? ' active' : ''}`}
              onClick={() => setTab(t.id)}
            >
              {t.label}
            </button>
          ))}
        </nav>

        {err && <p className="error">{err}</p>}

        {tab === 'groups' && (
          <div className="tc-page">
            <div className="tc-metric-grid">
              <div className="tc-metric">
                <div className="tc-metric-label">Групп</div>
                <div className="tc-metric-value">{overview?.groupCount ?? '—'}</div>
              </div>
              <div className="tc-metric">
                <div className="tc-metric-label">Учеников</div>
                <div className="tc-metric-value">{overview?.studentCount ?? '—'}</div>
              </div>
              <div className="tc-metric">
                <div className="tc-metric-label">Активных заданий</div>
                <div className="tc-metric-value">{overview?.activeAssignments ?? '—'}</div>
              </div>
              <div className="tc-metric">
                <div className="tc-metric-label">Завершено заданий</div>
                <div className="tc-metric-value">{overview?.completedAssignments ?? '—'}</div>
              </div>
            </div>

            <div className="tc-group-grid">
              {groups.map((g) => (
                <button
                  key={g.id}
                  type="button"
                  className={`tc-group-card${selectedGroupId === g.id ? ' active-group' : ''}`}
                  onClick={() => setSelectedGroupId(g.id)}
                >
                  <div className="tc-group-name">{g.name}</div>
                  <div className="tc-group-meta">
                    {g.memberCount} учеников · {g.activeAssignmentCount} заданий
                  </div>
                  <div className="tc-code-badge">{g.joinCode}</div>
                </button>
              ))}
              <button
                type="button"
                className="tc-group-card tc-group-add"
                onClick={() => setShowNewGroup(true)}
              >
                <span style={{ fontSize: '1.1rem' }}>+</span>
                <span>Создать группу</span>
              </button>
            </div>

            {showNewGroup && (
              <div className="card" style={{ marginBottom: '1rem' }}>
                <div className="field">
                  <label htmlFor="new-group-name">Название группы</label>
                  <input
                    id="new-group-name"
                    value={newGroupName}
                    onChange={(e) => setNewGroupName(e.target.value)}
                    placeholder="11 «А» класс"
                  />
                </div>
                <div style={{ display: 'flex', gap: '0.5rem' }}>
                  <button type="button" className="btn btn-primary" disabled={busy} onClick={createGroup}>
                    Создать
                  </button>
                  <button type="button" className="btn btn-ghost" onClick={() => setShowNewGroup(false)}>
                    Отмена
                  </button>
                </div>
              </div>
            )}

            {groupDetail && (
              <div className="card tc-card-flat">
                <div className="tc-card-head">
                  <div className="tc-card-title">{groupDetail.name} — состав</div>
                  <button type="button" className="btn btn-ghost" style={{ fontSize: '0.85rem' }} onClick={() => copyCode(groupDetail.joinCode)}>
                    Код: {groupDetail.joinCode}
                  </button>
                </div>
                {groupDetail.members.length === 0 && (
                  <p className="muted">Пока нет учеников. Дайте им код для вступления.</p>
                )}
                {groupDetail.members.map((m) => (
                  <div key={m.userId} className="tc-student-row">
                    <div className="tc-avatar">{initials(m.displayName)}</div>
                    <div className="tc-student-name">{m.displayName}</div>
                    <span className={`tc-badge ${pctBadgeClass(m.lastPercent)}`}>
                      {m.lastPercent != null ? `${m.lastPercent}%` : '—'}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {tab === 'assign' && (
          <div className="tc-page">
            <div className="card tc-card-flat">
              <div className="tc-card-head">
                <div className="tc-card-title">Активные задания</div>
                <button type="button" className="btn btn-primary" onClick={() => setTab('newassign')}>
                  Новое задание
                </button>
              </div>
              {activeAssignments.length === 0 && <p className="muted">Нет активных заданий</p>}
              {activeAssignments.map((a) => (
                <div key={a.id} className="tc-assign-row">
                  <div className="tc-assign-stripe active" />
                  <div className="tc-assign-info">
                    <div className="tc-assign-title">{a.title}</div>
                    <div className="tc-assign-meta">
                      {a.groupName} · дедлайн {fmtDate(a.deadline)} · выполнили {a.completedCount} из{' '}
                      {a.memberCount}
                    </div>
                  </div>
                  <span className="tc-badge tc-badge-blue">Активно</span>
                  <button
                    type="button"
                    className="btn btn-ghost"
                    style={{ fontSize: '0.8rem', marginLeft: '0.5rem' }}
                    disabled={busy}
                    onClick={() => completeAssignment(a.id)}
                  >
                    Завершить
                  </button>
                </div>
              ))}
            </div>

            <div className="card tc-card-flat">
              <div className="tc-card-title" style={{ marginBottom: '1rem' }}>
                Завершённые задания
              </div>
              {completedAssignments.length === 0 && <p className="muted">Нет завершённых заданий</p>}
              {completedAssignments.map((a) => (
                <div key={a.id} className="tc-assign-row">
                  <div className="tc-assign-stripe done" />
                  <div className="tc-assign-info">
                    <div className="tc-assign-title">{a.title}</div>
                    <div className="tc-assign-meta">
                      {a.groupName} · выполнили {a.completedCount} из {a.memberCount}
                    </div>
                  </div>
                  <span className="tc-badge tc-badge-gray">Завершено</span>
                </div>
              ))}
            </div>
          </div>
        )}

        {tab === 'stats' && (
          <div className="tc-page">
            <div className="tc-stats-mode">
              <button
                type="button"
                className={`tc-stats-mode-btn${statsMode === 'assignment' ? ' active' : ''}`}
                onClick={() => setStatsMode('assignment')}
              >
                По заданию
              </button>
              <button
                type="button"
                className={`tc-stats-mode-btn${statsMode === 'general' ? ' active' : ''}`}
                onClick={() => setStatsMode('general')}
              >
                Общая статистика
              </button>
            </div>

            <div className="tc-filters">
              {statsMode === 'assignment' ? (
                <>
                  <span className="muted">Задание:</span>
                  <select
                    value={statsAssignmentId}
                    onChange={(e) => setStatsAssignmentId(e.target.value)}
                    className="tc-select"
                  >
                    <option value="">Выберите задание</option>
                    {assignments.map((a) => (
                      <option key={a.id} value={a.id}>
                        {a.title} ({a.groupName})
                      </option>
                    ))}
                  </select>
                </>
              ) : (
                <>
                  <span className="muted">Группа:</span>
                  <select
                    value={statsGroupId}
                    onChange={(e) => setStatsGroupId(e.target.value)}
                    className="tc-select"
                  >
                    <option value="">Выберите группу</option>
                    {groups.map((g) => (
                      <option key={g.id} value={g.id}>
                        {g.name}
                      </option>
                    ))}
                  </select>
                </>
              )}
            </div>

            {stats && statsMetrics && (
              <>
                <div className="tc-metric-grid">
                  <div className="tc-metric">
                    <div className="tc-metric-label">Средний % класса</div>
                    <div className="tc-metric-value" style={{ color: '#854F0B' }}>
                      {statsMetrics.avg}%
                    </div>
                  </div>
                  <div className="tc-metric">
                    <div className="tc-metric-label">Освоили ≥80%</div>
                    <div className="tc-metric-value" style={{ color: '#3B6D11' }}>
                      {statsMetrics.mastered}
                    </div>
                  </div>
                  <div className="tc-metric">
                    <div className="tc-metric-label">Ниже 50%</div>
                    <div className="tc-metric-value" style={{ color: '#A32D2D' }}>
                      {statsMetrics.critical}
                    </div>
                  </div>
                  <div className="tc-metric">
                    <div className="tc-metric-label">Сдали работу</div>
                    <div className="tc-metric-value">
                      {stats.completedCount}/{stats.memberCount}
                    </div>
                  </div>
                </div>

                {cellDetail && (
                  <div className="card tc-cell-detail">
                    <div className="tc-card-head">
                      <div className="tc-card-title" style={{ textTransform: 'none', letterSpacing: 0 }}>
                        {cellDetail.studentName} — тема {cellDetail.topicKey}
                      </div>
                      <button type="button" className="btn btn-ghost" style={{ fontSize: '0.85rem' }} onClick={() => setCellDetail(null)}>
                        Закрыть
                      </button>
                    </div>
                    {cellDetail.subtopics.length === 0 && (
                      <p className="muted" style={{ margin: 0 }}>В этой теме нет подтем в выбранном задании</p>
                    )}
                    {cellDetail.subtopics.map((st) => (
                      <div key={st.subtopicId} className="tc-subtopic-stat-row">
                        <span className="tc-subtopic-stat-name">{st.subtopicName}</span>
                        {st.attempted ? (
                          <span className={`tc-badge ${pctBadgeClass(st.percent)}`}>
                            {st.percent}%
                            {statsMode === 'general' && st.totalCount > 1 && (
                              <span style={{ fontWeight: 400, marginLeft: 4 }}>
                                ({st.correctCount}/{st.totalCount})
                              </span>
                            )}
                          </span>
                        ) : (
                          <span className="muted">не решено</span>
                        )}
                      </div>
                    ))}
                  </div>
                )}

                <div className="card tc-card-flat">
                  <div className="tc-card-title" style={{ marginBottom: '0.75rem' }}>
                    {stats.generalStats
                      ? `Общая статистика — ${stats.groupName}`
                      : `Тепловая карта — ${stats.title}`}
                  </div>
                  <p className="muted" style={{ marginTop: 0, marginBottom: '0.75rem', fontSize: '0.85rem' }}>
                    Нажмите на ячейку темы, чтобы увидеть подтемы и процент верных ответов
                  </p>
                  <div style={{ overflowX: 'auto' }}>
                    <table className="tc-heat-table">
                      <thead>
                        <tr>
                          <th style={{ width: 130 }}>Ученик</th>
                          {stats.topicColumns.map((c) => (
                            <th key={c.key}>{c.label}</th>
                          ))}
                          <th>%</th>
                        </tr>
                      </thead>
                      <tbody>
                        {stats.students.map((s, si) => (
                          <tr key={s.userId}>
                            <td style={{ fontWeight: 500 }}>{s.displayName}</td>
                            {(stats.heatMap[si] || []).map((code, ci) => (
                              <td key={ci}>
                                <button
                                  type="button"
                                  className={`tc-heat-cell-btn ${heatClass(code)}${
                                    cellDetail?.studentIndex === si && cellDetail?.topicIndex === ci ? ' selected' : ''
                                  }`}
                                  onClick={() =>
                                    setCellDetail({
                                      studentIndex: si,
                                      topicIndex: ci,
                                      studentName: s.displayName,
                                      topicKey: stats.topicColumns[ci]?.key,
                                      subtopics: stats.subtopicCells?.[si]?.[ci] ?? [],
                                    })
                                  }
                                  title="Подтемы"
                                  aria-label={`Подтемы: ${s.displayName}, тема ${stats.topicColumns[ci]?.key}`}
                                />
                              </td>
                            ))}
                            <td>
                              {s.completed && s.percent != null ? (
                                <span className={`tc-badge ${pctBadgeClass(s.percent)}`}>{s.percent}%</span>
                              ) : (
                                <span className="muted">—</span>
                              )}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                  <div className="tc-heat-legend">
                    <span>
                      <span className="tc-legend-dot green" />≥80%
                    </span>
                    <span>
                      <span className="tc-legend-dot amber" />50–79%
                    </span>
                    <span>
                      <span className="tc-legend-dot red" />&lt;50%
                    </span>
                    <span>
                      <span className="tc-legend-dot gray" />нет данных
                    </span>
                  </div>
                </div>
              </>
            )}

            {statsMode === 'assignment' && !statsAssignmentId && (
              <p className="muted">Выберите задание для просмотра статистики</p>
            )}
            {statsMode === 'general' && !statsGroupId && (
              <p className="muted">Выберите группу для общей статистики</p>
            )}
          </div>
        )}

        {tab === 'newassign' && (
          <div className="tc-page">
            <div className="tc-modal-wrap">
              <div className="tc-modal card">
                <div className="tc-modal-title">Новое задание</div>

                <div className="field">
                  <label htmlFor="assign-title">Название задания</label>
                  <input
                    id="assign-title"
                    value={newTitle}
                    onChange={(e) => setNewTitle(e.target.value)}
                    placeholder="Тренинг: гражданское право"
                  />
                </div>

                <div className="field">
                  <label htmlFor="assign-group">Группа</label>
                  <select
                    id="assign-group"
                    value={newGroupId}
                    onChange={(e) => setNewGroupId(e.target.value)}
                    disabled={groups.length === 0}
                  >
                    {groups.length === 0 && <option value="">Сначала создайте группу</option>}
                    {groups.map((g) => (
                      <option key={g.id} value={g.id}>
                        {g.name}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="field">
                  <label>Шаг 1 — выберите темы</label>
                  <div className="tc-topic-grid">
                    {visibleTopics.map((t) => {
                      const key = topicKey(t.name)
                      return (
                        <button
                          key={t.id}
                          type="button"
                          className={`tc-topic-check${selectedTopicIds.has(t.id) ? ' sel' : ''}`}
                          onClick={() => toggleTopic(t.id)}
                        >
                          {key}
                        </button>
                      )
                    })}
                  </div>
                </div>

                <div className="field">
                  <label>Шаг 2 — выберите подтемы (навыки)</label>
                  <div className="tc-subtopic-area">
                    {visibleTopics
                      .filter((t) => selectedTopicIds.has(t.id))
                      .map((t) => (
                        <div key={t.id} className="tc-subtopic-block">
                          <div className="tc-subtopic-head">
                            {t.name}
                            <button type="button" className="tc-select-all" onClick={() => selectAllInTopic(t)}>
                              выбрать все
                            </button>
                          </div>
                          <div className="tc-subtopic-list">
                            {t.subtopics
                              .filter((s) => s.taskCount > 0)
                              .map((s) => {
                                const lvl = parseLevel(s.name)
                                return (
                                  <label key={s.id} className="tc-subtopic-item">
                                    <input
                                      type="checkbox"
                                      checked={selectedSubtopicIds.has(s.id)}
                                      onChange={() => toggleSubtopic(s.id)}
                                    />
                                    <span>{s.name}</span>
                                    {lvl && (
                                      <span className={`tc-subtopic-level tc-l${lvl === 'З' ? 'z' : lvl === 'У' ? 'u' : 'v'}`}>
                                        [{lvl}]
                                      </span>
                                    )}
                                  </label>
                                )
                              })}
                          </div>
                        </div>
                      ))}
                    {selectedTopicIds.size === 0 && (
                      <p className="muted" style={{ padding: '1rem', textAlign: 'center' }}>
                        Выберите темы выше — здесь появятся подтемы
                      </p>
                    )}
                  </div>
                </div>

                <div className="field">
                  <label htmlFor="assign-deadline">Дедлайн</label>
                  <input
                    id="assign-deadline"
                    type="date"
                    value={newDeadline}
                    onChange={(e) => setNewDeadline(e.target.value)}
                  />
                </div>

                <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
                  <button type="button" className="btn btn-ghost" onClick={() => setTab('assign')}>
                    Отмена
                  </button>
                  <button type="button" className="btn btn-primary" disabled={busy} onClick={createAssignment}>
                    Назначить
                  </button>
                </div>
              </div>
            </div>
          </div>
        )}
      </div>
    </>
  )
}
