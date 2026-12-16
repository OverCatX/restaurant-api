import axios from 'axios'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'https://localhost:8443', // Spring Boot HTTPS
  withCredentials: true, // send the HttpOnly auth cookie
})

export default api
