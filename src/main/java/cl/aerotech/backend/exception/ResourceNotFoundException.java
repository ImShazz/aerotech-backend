package cl.aerotech.backend.exception;

/**
 * Recurso inexistente (HTTP 404).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String mensaje) {
        super(mensaje);
    }
}
