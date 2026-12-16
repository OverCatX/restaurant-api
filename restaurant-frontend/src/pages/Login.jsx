import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import api from '../api/axios'
import GoogleLoginButton from '../components/GoogleLoginButton'

export default function Login() {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()

  async function handleLogin(e) {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      await api.post('/api/auth/login', { username, password })
      navigate('/restaurant') // redirect after login
    } catch (err) {
      console.error('Login error:', err)
      // generic message: do not reveal whether the username exists
      setError('Invalid username or password')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="card">
      <h1>Login</h1>
      <form onSubmit={handleLogin} className="form">
        <input
          type="text"
          placeholder="Username"
          autoComplete="username"
          value={username}
          onChange={(e) => setUsername(e.target.value)}
          required
        />
        <input
          type="password"
          placeholder="Password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        <button type="submit" disabled={loading}>
          {loading ? 'Logging in…' : 'Login'}
        </button>
        {error && <div className="error">{error}</div>}
      </form>

      <h2>Google Login</h2>
      <GoogleLoginButton />

      <p>
        No account yet? <Link to="/register">Register here</Link>
      </p>
    </div>
  )
}
