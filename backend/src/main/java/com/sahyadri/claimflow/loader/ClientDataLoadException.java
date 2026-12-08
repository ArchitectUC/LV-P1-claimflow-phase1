package com.sahyadri.claimflow.loader;

/** The client file could not be read in full. Messages never contain row values (customer PII). */
public class ClientDataLoadException extends RuntimeException {

    public ClientDataLoadException(String message) {
        super(message);
    }

    public ClientDataLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
