import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import api from '../api/axios'
import { errorMessage } from '../api/errors'

export default function Register() {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [name, setName] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()

  async function handleSignup(e) {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      await api.post('/api/auth/signup', { username, password, name })
      // After successful signup → redirect to login page
      navigate('/login')
    } catch (err) {
      console.error(err)
      setError(errorMessage(err, 'Signup failed. Try a different username.'))
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="card">
      <h1>Create Account</h1>
      <form onSubmit={handleSignup} className="form">
        <input
          type="text"
          placeholder="Full Name"
          autoComplete="name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          required
        />
        <input
          type="text"
          placeholder="Username (at least 4 characters)"
          autoComplete="username"
          value={username}
          onChange={(e) => setUsername(e.target.value)}
          minLength={4}
          required
        />
        <input
          type="password"
          placeholder="Password (at least 8 characters)"
          autoComplete="new-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          minLength={8}
          required
        />
        <button type="submit" disabled={loading}>
          {loading ? 'Signing up…' : 'Register'}
        </button>
        {error && <div className="error">{error}</div>}
      </form>

      <p>
        Already have an account? <Link to="/login">Login here</Link>
      </p>
    </div>
  )
}
