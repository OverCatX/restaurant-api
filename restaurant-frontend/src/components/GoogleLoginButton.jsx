import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api from '../api/axios'

// Lab 9: the client id comes from .env instead of being hard-coded
const GOOGLE_CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID

export default function GoogleLoginButton() {
  const buttonRef = useRef(null)
  const navigate = useNavigate()
  const [error, setError] = useState('')

  useEffect(() => {
    if (!GOOGLE_CLIENT_ID) return
    let cancelled = false

    async function handleCredentialResponse(response) {
      try {
        // response.credential is a JWT (Google ID token); the backend verifies it
        // and replies with our own HttpOnly session cookie
        await api.post('/api/auth/google', { credential: response.credential })
        navigate('/restaurant')
      } catch (err) {
        console.error('Google login failed', err)
        setError('Google login failed. Please try again.')
      }
    }

    function init() {
      if (cancelled || !window.google?.accounts?.id || !buttonRef.current) return
      window.google.accounts.id.initialize({
        client_id: GOOGLE_CLIENT_ID,
        callback: handleCredentialResponse,
      })
      window.google.accounts.id.renderButton(buttonRef.current, {
        theme: 'outline',
        size: 'large',
        text: 'continue_with',
        shape: 'rectangular',
        width: 240,
      })
    }

    // the Google script is loaded async, so it may not be ready yet
    if (window.google?.accounts?.id) {
      init()
    } else {
      const script = document.querySelector('script[src*="accounts.google.com/gsi/client"]')
      script?.addEventListener('load', init)
      return () => {
        cancelled = true
        script?.removeEventListener('load', init)
      }
    }
    return () => {
      cancelled = true
    }
  }, [navigate])

  if (!GOOGLE_CLIENT_ID) {
    return <p className="muted">Google login is not configured (set VITE_GOOGLE_CLIENT_ID).</p>
  }

  return (
    <>
      <div ref={buttonRef}></div>
      {error && <div className="error">{error}</div>}
    </>
  )
}
