import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import api from '../api/axios'
import { errorMessage } from '../api/errors'

export default function RestaurantAdd() {
  const [name, setName] = useState('')
  const [rating, setRating] = useState('')
  const [location, setLocation] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()

  // only admins may open this page (the backend enforces it as well)
  useEffect(() => {
    api.get('/api/auth/me')
      .then((me) => {
        if (me.data.role !== 'ROLE_ADMIN') navigate('/restaurant')
      })
      .catch(() => navigate('/login'))
  }, [navigate])

  async function handleRestaurantAdd(e) {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      await api.post('/api/restaurants', { name, rating: Number(rating), location })
      navigate('/restaurant')
    } catch (err) {
      console.error(err)
      setError(errorMessage(err, 'Adding a restaurant failed. Please try again.'))
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="card">
      <h1>Add Restaurant</h1>
      <form onSubmit={handleRestaurantAdd} className="form">
        <input
          type="text"
          placeholder="Name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          maxLength={100}
          required
        />
        <input
          type="number"
          placeholder="Rating (1-5)"
          value={rating}
          onChange={(e) => setRating(e.target.value)}
          min={1}
          max={5}
          step={0.1}
          required
        />
        <input
          type="text"
          placeholder="Location"
          value={location}
          onChange={(e) => setLocation(e.target.value)}
          maxLength={100}
          required
        />
        <button type="submit" disabled={loading}>
          {loading ? 'Adding Restaurant…' : 'Add Restaurant'}
        </button>
        {error && <div className="error">{error}</div>}
      </form>
      <p>
        <Link to="/restaurant">Back to list</Link>
      </p>
    </div>
  )
}
