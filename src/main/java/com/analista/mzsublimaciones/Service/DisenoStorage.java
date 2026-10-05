package com.analista.mzsublimaciones.Service;

import java.io.IOException;

public interface DisenoStorage {

    String guardar(byte[] contenido, String extension) throws IOException;

    byte[] leer(String clave) throws IOException;

    /**
     * Debe ser idempotente: el proceso de limpieza reintenta borrados si la base de datos falla.
     */
    void eliminar(String clave) throws IOException;
}
