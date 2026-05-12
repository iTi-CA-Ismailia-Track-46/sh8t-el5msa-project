package com.sh8tel5msa.crud.common.errors;

public class ResourceAlreadyExistsException extends RuntimeException {

    public ResourceAlreadyExistsException(Class<?> resource) {
        super(resource.getSimpleName() + " already exists");
    }
}
