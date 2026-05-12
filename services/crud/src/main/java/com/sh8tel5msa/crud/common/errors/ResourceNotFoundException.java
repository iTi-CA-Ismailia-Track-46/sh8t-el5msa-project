package com.sh8tel5msa.crud.common.errors;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(Class<?> resource, Integer id) {
        super(resource.getSimpleName() + " with ID: " + id + " is not found");
    }

    public ResourceNotFoundException(Class<?> resource, String id) {
        super(resource.getSimpleName() + " with ID: " + id + " is not found");
    }
}
