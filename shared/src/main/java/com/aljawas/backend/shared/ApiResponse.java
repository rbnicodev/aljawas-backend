package com.aljawas.backend.shared;

/**
 * Envoltorio de todas las respuestas JSON de la API.
 * Éxito: {@code success = true}, {@code data} y {@code message}.
 * Error: {@code success = false}, {@code error} (código estable en mayúsculas, para el frontend)
 * y {@code message} (texto para mostrar al usuario).
 */
public class ApiResponse<T> {
    private Boolean success;
    private T data;
    private String message;
    private String error;
    
    public ApiResponse() {}
    
    public ApiResponse(Boolean success, T data, String message) {
        this.success = success;
        this.data = data;
        this.message = message;
    }
    
    public ApiResponse(Boolean success, T data, String message, String error) {
        this.success = success;
        this.data = data;
        this.message = message;
        this.error = error;
    }
    
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, data, "Operación exitosa");
    }
    
    public static <T> ApiResponse<T> success(T data, String message) {
        return new ApiResponse<>(true, data, message);
    }
    
    public static <T> ApiResponse<T> error(String error, String message) {
        return new ApiResponse<>(false, null, message, error);
    }
    
    // Getters and Setters
    public Boolean getSuccess() {
        return success;
    }
    
    public void setSuccess(Boolean success) {
        this.success = success;
    }
    
    public T getData() {
        return data;
    }
    
    public void setData(T data) {
        this.data = data;
    }
    
    public String getMessage() {
        return message;
    }
    
    public void setMessage(String message) {
        this.message = message;
    }
    
    public String getError() {
        return error;
    }
    
    public void setError(String error) {
        this.error = error;
    }
}
