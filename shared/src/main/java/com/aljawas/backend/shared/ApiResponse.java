package com.aljawas.backend.shared;

import com.aljawas.backend.shared.paginacion.Pagina;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Envoltorio de todas las respuestas JSON de la API.
 * Éxito: {@code success = true}, {@code data} y {@code message}.
 * Error: {@code success = false}, {@code error} (código estable en mayúsculas, para el frontend)
 * y {@code message} (texto para mostrar al usuario).
 * Listados paginados: {@code data} es la página y {@code pagination} trae total, page, pageSize y hasMore.
 */
public class ApiResponse<T> {
    private Boolean success;
    private T data;
    private String message;
    private String error;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Paginacion pagination;

    /** Metadatos de un listado paginado. */
    public record Paginacion(long total, int page, int pageSize, boolean hasMore) {
    }
    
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
    
    public static <T> ApiResponse<java.util.List<T>> paginada(Pagina<T> pagina, String message) {
        ApiResponse<java.util.List<T>> respuesta = new ApiResponse<>(true, pagina.items(), message);
        respuesta.pagination = new Paginacion(pagina.total(), pagina.page(), pagina.pageSize(), pagina.hasMore());
        return respuesta;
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

    public Paginacion getPagination() {
        return pagination;
    }

    public void setPagination(Paginacion pagination) {
        this.pagination = pagination;
    }
}
