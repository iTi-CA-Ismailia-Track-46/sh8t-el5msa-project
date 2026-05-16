package com.sh8tel5msa.crud.common.storage;

import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.RemoveBucketArgs;
import io.minio.RemoveObjectsArgs;
import io.minio.Result;
import io.minio.messages.DeleteRequest;
import io.minio.messages.DeleteResult;
import io.minio.messages.Item;
import java.util.LinkedList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class StorageService {

    private final MinioClient minioClient;

    public void deleteBucket(String bucketName) {
        var objects = minioClient.listObjects(
            ListObjectsArgs.builder().bucket(bucketName).recursive(true).build()
        );
        List<DeleteRequest.Object> objectsToDelete = new LinkedList<>();

        try {
            for (Result<Item> obj : objects) {
                Item item = obj.get();
                objectsToDelete.add(
                    new DeleteRequest.Object(item.objectName())
                );
            }

            if (!objectsToDelete.isEmpty()) {
                Iterable<Result<DeleteResult.Error>> deleteErrors =
                    minioClient.removeObjects(
                        RemoveObjectsArgs.builder()
                            .bucket(bucketName)
                            .objects(objectsToDelete)
                            .build()
                    );

                for (Result<DeleteResult.Error> errorResult : deleteErrors) {
                    DeleteResult.Error error = errorResult.get();
                    log.warn(
                        "Failed to delete object: " +
                            error.objectName() +
                            "; " +
                            error.message()
                    );
                }
                log.info("Successfully emptied all objects from the bucket.");
            }

            minioClient.removeBucket(
                RemoveBucketArgs.builder().bucket(bucketName).build()
            );

            log.info("Bucket '" + bucketName + "' deleted successfully.");
        } catch (Exception e) {
            log.error(
                "Error occurred while deleting bucket: " + e.getMessage()
            );
        }
    }
}
