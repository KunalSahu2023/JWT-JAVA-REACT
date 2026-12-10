import {getAccessToken, setAccessToken} from "./tokenStore.js";
import axios from "axios";

const api = axios.create({
    baseURL: '/api',
    withCredentials: true,
})

// Before every request attach "Authorization Bearer <token>"
api.interceptors.request.use((config) => {
    const token = getAccessToken();
    if (token) config.headers.Authorization = `Bearer ${token}`
    return config;
})

// Only one refresh call at a time. If 3 requests fail together, they all wait for the same refresh.
// (Also protects against React StrictMode calling  effects twice in development).

let refreshPromise = null

export function refreshAccessToken() {
    if (!refreshPromise) {
        refreshPromise = axios
            .post('/api/auth/refresh', null, {withCredentials: true})
            .then((res) => {
                setAccessToken(res.data.accessToken);
                return res.data; // {accessToken, tokenType, expiresInMs,user
            })
            .finally(() => {
                refreshPromise = null;
            })
    }
    return refreshPromise;
}

//Auth Provider : register a callback here so we can get log the user from outside  react
let onSessionExpired = () => {
}

export function setSessionExpiredHandler(handler) {
    onSessionExpired = handler;
}

// After every response: if 401 -> try to refresh once, then retry the original request.

api.interceptors.response.use(
    (response) => response,
    async (error) => {
        const original = error.config
        const isAuthCall = original?.url?.startsWith('/auth/')

        if (error.response?.status === 401 && original && !original._retry && !isAuthCall) {
            original._retry = true
            try {
                await refreshAccessToken()
                return api(original) //retry with the new token
            } catch (refreshError) {
                setAccessToken(null)
                onSessionExpired()
                return Promise.reject(refreshError)
            }
        }
        return Promise.reject(error);
    },
)


export default api




