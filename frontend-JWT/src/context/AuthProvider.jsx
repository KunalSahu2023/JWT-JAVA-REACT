import {useEffect, useState} from "react";
import api, {refreshAccessToken, setSessionExpiredHandler} from "../api/axios.js";
import {setAccessToken} from "../api/tokenStore.js";
import {AuthContext} from "./AuthContext.js";

export function AuthProvider({ children }){
    const [user, setUser] = useState(null)
    // true until whether we know that user is logged in (cookie check on page load).
    const [loading, setLoading] = useState(true)

    useEffect(()=>{
    // If a refresh fails anywhere (e.g. refesh token expired), log the user out in the UI.
    setSessionExpiredHandler(() => setUser(null))

    //Page was reloaded ? The access token is gone, but the refresh cookie may still be valid.
    refreshAccessToken()
        .then((data)=> setUser(data.user))
        .catch(()=> setUser(null))
        .finally(() => setLoading(false))
},[])

    async function login(email, password){
        const {data} = await api.post('/auth/login', {email, password})
        setAccessToken(data.accessToken)
        setUser(data.user)
        return data.user
    }

    async function register(name, email, password){
        await api.post('/auth/register', {name, email, password})
}
    async function logout(){
        try{
            await api.post('/auth/logout')
        } finally {
            setAccessToken(null)
            setUser(null)
        }
    }

    const value = {
        user, loading,
        isAuthenticated: user != null,
        isAdmin: user?.role === 'ADMIN',
        login, register, logout
    }

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}