package com.novara.service.material;

import com.novara.service.StudentResources;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

@Service
public class MaterialRetrieval {
    private final StudentResources resources;
    private final MaterialStorage storage;

    public MaterialRetrieval(StudentResources resources, MaterialStorage storage) {
        this.resources = resources;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public MaterialContent open(long materialId) {
        // StudentResources checks CurrentAccount and active ancestors in this transaction.
        var material = resources.material(materialId);
        try {
            return storage.open(material.getStorageKey(), material.getSizeBytes());
        } catch (IOException unavailable) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
