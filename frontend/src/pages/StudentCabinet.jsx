import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import api from '../api'
import { useAuth } from '../auth'

const TABS = [
  { id: 'groups', label: 'Мои группы' },
  { id: 'assign', label: 'Задания' },
  { id: 'stats', label: 'Статистика' },
]

const ALLOC_KEY = 'egeVariantAllocations'
const TASKS_KEY = 'egeVariantTasks'
const ASSIGNMENT_KEY = 'egeAssignmentId'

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

function StatsPanel({ stats, statsMode, cellDetail, setCellDetail, emptyHint }) {
  const statsMetrics = stats
    ? {
        avg: stats.avgPercent,
        mastered: stats.students.filter((s) => s.completed && s.percent >= 80).length,
        critical: stats.students.filter((s) => s.completed && s.percent != null && s.percent < 50).length,
      }
    : null

  if (!stats || !statsMetrics) {
    return emptyHint ? <p className="muted">{emptyHint}</p> : null
  }

  if (stats.topicColumns.length === 0) {
    return emptyHint ? <p className="muted">{emptyHint}</p> : <p className="muted">Нет данных</p>
  }

  return (
    <>
      <div className="tc-metric-grid">
        <div className="tc-metric">
          <div className="tc-metric-label">Средний %</div>
          <div className="tc-metric-value" style={{ color: '#854F0B' }}>
            {statsMetrics.avg}%
          </div>
        </div>
        <div className="tc-metric">
          <div className="tc-metric-label">Освоено ≥80%</div>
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
          <div className="tc-metric-label">Попыток</div>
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
            <p className="muted" style={{ margin: 0 }}>Нет подтем в этой теме</p>
          )}
          {cellDetail.subtopics.map((st) => (
            <div key={st.subtopicId} className="tc-subtopic-stat-row">
              <span className="tc-subtopic-stat-name">{st.subtopicName}</span>
              {st.attempted ? (
                <span className={`tc-badge ${pctBadgeClass(st.percent)}`}>
                  {st.percent}%
                  {(statsMode === 'general' || statsMode === 'personal') && st.totalCount > 1 && (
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
            : statsMode === 'personal'
              ? 'Личная статистика — самостоятельная тренировка'
              : `Тепловая карта — ${stats.title}`}
        </div>
        <p className="muted" style={{ marginTop: 0, marginBottom: '0.75rem', fontSize: '0.85rem' }}>
          Нажмите на ячейку темы, чтобы увидеть подтемы и процент верных ответов
        </p>
        {stats.students.length === 0 || stats.topicColumns.length === 0 ? (
          <p className="muted">Пока нет данных для отображения</p>
        ) : (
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
                {stats.students.map((s, rowIndex) => (
                  <tr key={s.userId}>
                    <td style={{ fontWeight: 500 }}>{s.displayName}</td>
                    {(stats.heatMap[rowIndex] || []).map((code, ci) => (
                      <td key={ci}>
                        <button
                          type="button"
                          className={`tc-heat-cell-btn ${heatClass(code)}${
                            cellDetail?.topicIndex === ci && cellDetail?.studentIndex === rowIndex ? ' selected' : ''
                          }`}
                          onClick={() =>
                            setCellDetail({
                              studentIndex: rowIndex,
                              topicIndex: ci,
                              studentName: s.displayName,
                              topicKey: stats.topicColumns[ci]?.key,
                              subtopics: stats.subtopicCells?.[rowIndex]?.[ci] ?? [],
                            })
                          }
                          title="Подтемы"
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
        )}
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
  )
}

export default function StudentCabinet() {
  const nav = useNavigate()
  const { user, logout, isTeacher, isAdmin } = useAuth()
  const [tab, setTab] = useState('groups')
  const [err, setErr] = useState('')

  const [groups, setGroups] = useState([])
  const [selectedGroupId, setSelectedGroupId] = useState(null)
  const [groupDetail, setGroupDetail] = useState(null)
  const [joinCode, setJoinCode] = useState('')
  const [joinBusy, setJoinBusy] = useState(false)

  const [assignments, setAssignments] = useState([])
  const [assignBusyId, setAssignBusyId] = useState(null)

  const [statsMode, setStatsMode] = useState('assignment')
  const [statsAssignmentId, setStatsAssignmentId] = useState('')
  const [statsGroupId, setStatsGroupId] = useState('')
  const [stats, setStats] = useState(null)
  const [cellDetail, setCellDetail] = useState(null)

  const loadGroups = useCallback(async () => {
    const { data } = await api.get('/student/cabinet/groups')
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
    const { data } = await api.get('/student/cabinet/assignments')
    setAssignments(data)
    setStatsAssignmentId((prev) => {
      if (prev && data.some((a) => String(a.id) === String(prev))) return prev
      return data[0] ? String(data[0].id) : ''
    })
  }, [])

  const refreshAll = useCallback(async () => {
    setErr('')
    try {
      await Promise.all([loadGroups(), loadAssignments()])
    } catch {
      setErr('Не удалось загрузить данные кабинета')
    }
  }, [loadGroups, loadAssignments])

  useEffect(() => {
    refreshAll()
  }, [refreshAll])

  useEffect(() => {
    if (!selectedGroupId) {
      setGroupDetail(null)
      return
    }
    api
      .get(`/student/cabinet/groups/${selectedGroupId}`)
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
        .get(`/student/cabinet/assignments/${statsAssignmentId}/stats`)
        .then((r) => setStats(r.data))
        .catch(() => setStats(null))
      return
    }
    if (statsMode === 'general') {
      if (!statsGroupId) {
        setStats(null)
        return
      }
      api
        .get(`/student/cabinet/groups/${statsGroupId}/stats/general`)
        .then((r) => setStats(r.data))
        .catch(() => setStats(null))
      return
    }
    api
      .get('/student/cabinet/stats/personal')
      .then((r) => setStats(r.data))
      .catch(() => setStats(null))
  }, [statsMode, statsAssignmentId, statsGroupId])

  const activeAssignments = useMemo(
    () => assignments.filter((a) => a.status === 'ACTIVE'),
    [assignments]
  )
  const completedAssignments = useMemo(
    () => assignments.filter((a) => a.status === 'COMPLETED'),
    [assignments]
  )

  const joinGroup = async () => {
    const code = joinCode.trim()
    if (!code) {
      setErr('Введите код группы')
      return
    }
    setJoinBusy(true)
    setErr('')
    try {
      await api.post('/student/cabinet/groups/join', { joinCode: code })
      setJoinCode('')
      await refreshAll()
    } catch (ex) {
      const msg = ex.response?.data?.error || ex.response?.data?.message
      setErr(msg || 'Не удалось вступить в группу')
    } finally {
      setJoinBusy(false)
    }
  }

  const startAssignment = async (assignmentId) => {
    setAssignBusyId(assignmentId)
    setErr('')
    try {
      const { data } = await api.post(`/student/assignments/${assignmentId}/variant`)
      const tasks = data.tasks ?? []
      if (tasks.length === 0) {
        setErr('Не удалось собрать вариант')
        return
      }
      const allocations = tasks.map((t) => ({ subtopicId: t.subtopicId, count: 1 }))
      sessionStorage.setItem(ASSIGNMENT_KEY, String(assignmentId))
      sessionStorage.setItem(ALLOC_KEY, JSON.stringify(allocations))
      sessionStorage.setItem(TASKS_KEY, JSON.stringify(tasks))
      nav('/variant')
    } catch (ex) {
      setErr(ex.response?.data?.error || 'Не удалось начать задание')
    } finally {
      setAssignBusyId(null)
    }
  }

  if (user?.role === 'TEACHER') {
    return <Navigate to="/teacher" replace />
  }

  const selectedGroup = groups.find((g) => g.id === selectedGroupId)

  return (
    <>
      <header className="topbar">
        <Link className="brand" to="/">
          Кабинет ученика
        </Link>
        <div className="topbar-actions">
          <span className="muted">
            {user.displayName} <span className="badge">{user.role}</span>
          </span>
          <Link className="btn btn-ghost" to="/practice">
            Тренировка
          </Link>
          {isTeacher && (
            <Link className="btn btn-ghost" to="/teacher">
              Кабинет учителя
            </Link>
          )}
          {isAdmin && (
            <Link className="btn btn-ghost" to="/admin">
              Админка
            </Link>
          )}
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
            {groups.length === 0 ? (
              <div className="card">
                <h2 style={{ marginTop: 0, fontSize: '1.1rem' }}>Вступить в группу</h2>
                <p className="muted" style={{ marginTop: 0 }}>
                  Введите код от учителя, чтобы видеть задания и статистику класса.
                </p>
                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
                  <input
                    value={joinCode}
                    onChange={(e) => setJoinCode(e.target.value.toUpperCase())}
                    placeholder="KL7X2"
                    style={{ maxWidth: 140, padding: '0.55rem 0.75rem', borderRadius: 10, border: '1px solid var(--border)' }}
                  />
                  <button type="button" className="btn btn-primary" disabled={joinBusy} onClick={joinGroup}>
                    {joinBusy ? '…' : 'Вступить'}
                  </button>
                </div>
              </div>
            ) : (
              <>
                <div className="tc-metric-grid">
                  <div className="tc-metric">
                    <div className="tc-metric-label">Группа</div>
                    <div className="tc-metric-value" style={{ fontSize: '1rem' }}>
                      {selectedGroup?.name ?? '—'}
                    </div>
                  </div>
                  <div className="tc-metric">
                    <div className="tc-metric-label">Учитель</div>
                    <div className="tc-metric-value" style={{ fontSize: '1rem' }}>
                      {selectedGroup?.teacherName ?? '—'}
                    </div>
                  </div>
                  <div className="tc-metric">
                    <div className="tc-metric-label">Одноклассников</div>
                    <div className="tc-metric-value">{selectedGroup?.memberCount ?? 0}</div>
                  </div>
                  <div className="tc-metric">
                    <div className="tc-metric-label">Активных заданий</div>
                    <div className="tc-metric-value">{selectedGroup?.activeAssignmentCount ?? 0}</div>
                  </div>
                </div>

                {groups.length > 1 && (
                  <div className="tc-filters" style={{ marginBottom: '1rem' }}>
                    <span className="muted">Группа:</span>
                    <select
                      value={selectedGroupId ?? ''}
                      onChange={(e) => setSelectedGroupId(Number(e.target.value))}
                      className="tc-select"
                    >
                      {groups.map((g) => (
                        <option key={g.id} value={g.id}>
                          {g.name}
                        </option>
                      ))}
                    </select>
                  </div>
                )}

                {groupDetail && (
                  <div className="card tc-card-flat">
                    <div className="tc-card-head">
                      <div className="tc-card-title">{groupDetail.name} — одноклассники</div>
                    </div>
                    {groupDetail.classmates.map((m) => (
                      <div key={m.userId} className="tc-student-row">
                        <div className="tc-avatar">{initials(m.displayName)}</div>
                        <div className="tc-student-name">
                          {m.displayName}
                          {m.userId === user.userId && (
                            <span className="muted" style={{ marginLeft: 6 }}>
                              (вы)
                            </span>
                          )}
                        </div>
                        <span className={`tc-badge ${pctBadgeClass(m.lastPercent)}`}>
                          {m.lastPercent != null ? `${m.lastPercent}%` : '—'}
                        </span>
                      </div>
                    ))}
                  </div>
                )}
              </>
            )}
          </div>
        )}

        {tab === 'assign' && (
          <div className="tc-page">
            {groups.length === 0 && (
              <p className="muted">Сначала вступите в группу учителя во вкладке «Мои группы».</p>
            )}
            {groups.length > 0 && (
              <>
                <div className="card tc-card-flat">
                  <div className="tc-card-title" style={{ marginBottom: '1rem' }}>
                    Активные задания
                  </div>
                  {activeAssignments.length === 0 && <p className="muted">Нет активных заданий</p>}
                  {activeAssignments.map((a) => (
                    <div key={a.id} className="tc-assign-row">
                      <div className="tc-assign-stripe active" />
                      <div className="tc-assign-info">
                        <div className="tc-assign-title">{a.title}</div>
                        <div className="tc-assign-meta">
                          {a.groupName} · дедлайн {fmtDate(a.deadline)} · {a.subtopicCount} навыков
                        </div>
                      </div>
                      {a.completed ? (
                        <span className={`tc-badge ${pctBadgeClass(a.percent)}`}>
                          {a.percent != null ? `${a.percent}%` : 'Выполнено'}
                        </span>
                      ) : (
                        <button
                          type="button"
                          className="btn btn-primary"
                          disabled={assignBusyId === a.id}
                          onClick={() => startAssignment(a.id)}
                        >
                          {assignBusyId === a.id ? '…' : 'Решить'}
                        </button>
                      )}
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
                          {a.groupName} · {a.subtopicCount} навыков
                        </div>
                      </div>
                      {a.completed ? (
                        <span className={`tc-badge ${pctBadgeClass(a.percent)}`}>
                          {a.percent != null ? `${a.percent}%` : 'Выполнено'}
                        </span>
                      ) : (
                        <span className="tc-badge tc-badge-gray">Не выполнено</span>
                      )}
                    </div>
                  ))}
                </div>
              </>
            )}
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
                disabled={groups.length === 0}
              >
                Общая статистика
              </button>
              <button
                type="button"
                className={`tc-stats-mode-btn${statsMode === 'personal' ? ' active' : ''}`}
                onClick={() => setStatsMode('personal')}
              >
                Личная статистика
              </button>
            </div>

            {statsMode === 'assignment' && (
              <div className="tc-filters">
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
              </div>
            )}

            {statsMode === 'general' && groups.length > 0 && (
              <div className="tc-filters">
                <span className="muted">Группа:</span>
                <select
                  value={statsGroupId}
                  onChange={(e) => setStatsGroupId(e.target.value)}
                  className="tc-select"
                >
                  {groups.map((g) => (
                    <option key={g.id} value={g.id}>
                      {g.name}
                    </option>
                  ))}
                </select>
              </div>
            )}

            {statsMode === 'personal' && (
              <p className="muted" style={{ marginTop: 0 }}>
                Результаты самостоятельных вариантов из раздела «Тренировка» (без заданий учителя).
              </p>
            )}

            <StatsPanel
              stats={stats}
              statsMode={statsMode}
              cellDetail={cellDetail}
              setCellDetail={setCellDetail}
              emptyHint={
                statsMode === 'assignment' && !statsAssignmentId
                  ? 'Выберите задание'
                  : statsMode === 'general' && groups.length === 0
                    ? 'Вступите в группу, чтобы видеть общую статистику'
                    : statsMode === 'personal' && stats?.topicColumns?.length === 0
                      ? 'Пройдите самостоятельный вариант в разделе «Тренировка»'
                      : null
              }
            />
          </div>
        )}
      </div>
    </>
  )
}
