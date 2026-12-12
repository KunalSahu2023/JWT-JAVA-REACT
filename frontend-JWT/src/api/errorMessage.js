
// Turns an axios error into a message we can show to the user
export function getErrorMessage(error, fallback = 'Something went wrong'){
    if(!error.response){
        return 'Cannot reach the server. Is the backend running on port 8080 ?';
    }
    return error.response.data?.message || fallback
}


export function getFieldErrors(error){
    return error.response?.data?.fieldErrors || {}
}