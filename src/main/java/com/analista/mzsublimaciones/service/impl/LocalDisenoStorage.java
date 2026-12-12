package com.analista.mzsublimaciones.service.impl;

import com.analista.mzsublimaciones.service.DisenoStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.design-storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalDisenoStorage implements DisenoStorage {

    private final Path directorio;

    public LocalDisenoStorage(
            @Value("${app.design-storage.local-directory:./data/designs}") String directorio
    ) {
        this.directorio = Path.of(directorio).toAbsolutePath().normalize();
    }

    @Override
    public String guardar(byte[] contenido, String extension) throws IOException {
        Files.createDirectories(directorio);
        String clave = UUID.randomUUID() + extension;
        Files.write(ruta(clave), contenido);
        return clave;
    }

    @Override
    public byte[] leer(String clave) throws IOException {
        return Files.readAllBytes(ruta(clave));
    }

    @Override
    public void eliminar(String clave) throws IOException {
        Files.deleteIfExists(ruta(clave));
    }

    private Path ruta(String clave) {
        Path ruta = directorio.resolve(clave).normalize();
        if (!ruta.getParent().equals(directorio)) {
            throw new IllegalArgumentException("Clave de almacenamiento inválida.");
        }
        return ruta;
    }
}
