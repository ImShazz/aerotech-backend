package cl.aerotech.backend.exception;

import org.springframework.http.HttpStatus;

/**
 * Error de regla de negocio con su codigo HTTP asociado.
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus estado;

    public BusinessException(String mensaje) {
        this(HttpStatus.BAD_REQUEST, mensaje);
    }

    public BusinessException(HttpStatus estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    public HttpStatus getEstado() {
        return estado;
    }
}
