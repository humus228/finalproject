import { useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import api from '../api'
import { useAuth } from '../auth'

export default function AdminPage() {
  const { user, logout, isAdmin } = useAuth()
  const [users, setUsers] = useState([])
  const [msg, setMsg] = useState('')

  useEffect(() => {
    api.get('/admin/users').then((r) => setUsers(r.data))
  }, [])

  if (!isAdmin) return <Navigate to="/" replace />

  const grant = async (userId) => {
    try {
      const { data } = await api.post(`/admin/users/${userId}/grant-teacher`)
      setUsers((prev) => prev.map((u) => (u.id === data.id ? data : u)))
      setMsg('Права учителя выданы')
    } catch (ex) {
      setMsg(ex.response?.data?.error || 'Ошибка')
    }
  }

  return (
    <>
      <header className="topbar">
        <Link className="brand" to="/admin">Администрирование</Link>
        <div className="topbar-actions">
          <span className="muted">{user.displayName}</span>
          <Link className="btn btn-ghost" to="/">К ученику</Link>
          <button type="button" className="btn btn-ghost" onClick={logout}>Выйти</button>
        </div>
      </header>
      <div className="container">
        <h1 style={{ marginTop: 0 }}>Пользователи</h1>
        {msg && <p className="muted">{msg}</p>}
        <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.9rem' }}>
          <thead>
            <tr>
              <th style={{ textAlign: 'left', padding: '0.5rem', borderBottom: '1px solid var(--border)' }}>Email</th>
              <th style={{ textAlign: 'left', padding: '0.5rem', borderBottom: '1px solid var(--border)' }}>Имя</th>
              <th style={{ textAlign: 'left', padding: '0.5rem', borderBottom: '1px solid var(--border)' }}>Роль</th>
              <th style={{ padding: '0.5rem', borderBottom: '1px solid var(--border)' }}></th>
            </tr>
          </thead>
          <tbody>
            {users.map((u) => (
              <tr key={u.id}>
                <td style={{ padding: '0.5rem', borderBottom: '1px solid var(--border)' }}>{u.email}</td>
                <td style={{ padding: '0.5rem', borderBottom: '1px solid var(--border)' }}>{u.displayName}</td>
                <td style={{ padding: '0.5rem', borderBottom: '1px solid var(--border)' }}>
                  <span className="badge">{u.role}</span>
                </td>
                <td style={{ padding: '0.5rem', borderBottom: '1px solid var(--border)' }}>
                  {u.role === 'STUDENT' && (
                    <button className="btn btn-ghost" style={{ fontSize: '0.8rem' }} onClick={() => grant(u.id)}>
                      Сделать учителем
                    </button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  )
}
