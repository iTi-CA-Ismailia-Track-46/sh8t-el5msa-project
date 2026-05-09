package com.sh8tel5msa.crud.common.errors;

public class ResourceAlreadyExists extends RuntimeException {

    public ResourceAlreadyExists(Class<?> resource) {
        super(resource.getSimpleName() + " already exists");
    }
}
