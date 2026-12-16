import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import api from '../api/axios'

const PAGE_SIZE = 10

export default function Restaurant() {
  const [restaurants, setRestaurants] = useState([])
  const [pageInfo, setPageInfo] = useState({ number: 0, totalPages: 0 })
  const [offset, setOffset] = useState(0)
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const navigate = useNavigate()

  useEffect(() => {
    async function init() {
      try {
        // 1. Validate user is logged in (and get the role)
        const me = await api.get('/api/auth/me')
        setUser(me.data)

        // 2. Fetch one page of restaurants (Lab 6 pagination)
        const res = await api.get('/api/restaurants', {
          params: { offset, pageSize: PAGE_SIZE, sortBy: 'name' },
        })
        setRestaurants(res.data.content)
        setPageInfo(res.data.page)
      } catch (error) {
        console.error(error)
        navigate('/login') // if not authenticated, go to login
      } finally {
        setLoading(false)
      }
    }

    init()
  }, [navigate, offset])

  async function handleLogout() {
    try {
      await api.post('/api/auth/logout')
    } catch {
      // ignore - we go to the login page anyway
    }
    navigate('/login')
  }

  if (loading) {
    return <div className="page">Loading...</div>
  }

  // Lab 8 homework: different menu for admins and users
  const isAdmin = user?.role === 'ROLE_ADMIN'

  return (
    <div className="page">
      <header className="topbar">
        <h1>Restaurant List</h1>
        <nav>
          {isAdmin && <Link to="/restaurant/add" className="button">Add Restaurant</Link>}
          <button onClick={handleLogout} className="secondary">Logout</button>
        </nav>
      </header>

      <p>
        Welcome, <strong>{user.name || user.username}</strong>{' '}
        <span className={isAdmin ? 'badge admin' : 'badge'}>{isAdmin ? 'Admin' : 'User'}</span>
      </p>

      <table>
        <thead>
          <tr>
            <th>Name</th>
            <th>Rating</th>
            <th>Location</th>
          </tr>
        </thead>
        <tbody>
          {restaurants.length === 0 && (
            <tr>
              <td colSpan={3} className="muted">No restaurants yet.</td>
            </tr>
          )}
          {restaurants.map((r) => (
            <tr key={r.id}>
              <td>{r.name}</td>
              <td>{r.rating}</td>
              <td>{r.location}</td>
            </tr>
          ))}
        </tbody>
      </table>

      {pageInfo.totalPages > 1 && (
        <div className="pager">
          <button className="secondary" disabled={offset === 0}
                  onClick={() => setOffset((o) => o - 1)}>
            Previous
          </button>
          <span>Page {pageInfo.number + 1} of {pageInfo.totalPages}</span>
          <button className="secondary" disabled={offset + 1 >= pageInfo.totalPages}
                  onClick={() => setOffset((o) => o + 1)}>
            Next
          </button>
        </div>
      )}
    </div>
  )
}
