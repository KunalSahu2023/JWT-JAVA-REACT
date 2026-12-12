
// The access token lives only in memory (a normal JS variable).
// Not in localStorage -> a malicious script cannot simply read it later.
// On Page reload it's gone, and we get a new one Using the refresh-token cookie.

let accessToken = null;
export function getAccessToken(){
    return accessToken;
}

export function setAccessToken(token){
    accessToken = token;
}