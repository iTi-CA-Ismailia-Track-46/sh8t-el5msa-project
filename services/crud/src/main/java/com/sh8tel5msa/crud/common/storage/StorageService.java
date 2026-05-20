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
                    log.atWarn()
                        .setMessage("Failed to delete bucket object")
                        .addKeyValue("action", "delete_bucket_object_failed")
                        .addKeyValue("bucket_name", bucketName)
                        .addKeyValue("object_name", error.objectName())
                        .addKeyValue("error", error.message())
                        .log();
                }
                log.atInfo()
                    .setMessage("Emptied bucket objects")
                    .addKeyValue("action", "delete_bucket_objects_success")
                    .addKeyValue("bucket_name", bucketName)
                    .addKeyValue("count", objectsToDelete.size())
                    .log();
            }

            minioClient.removeBucket(
                RemoveBucketArgs.builder().bucket(bucketName).build()
            );

            log.atInfo()
                .setMessage("Deleted bucket")
                .addKeyValue("action", "delete_bucket_success")
                .addKeyValue("bucket_name", bucketName)
                .log();
        } catch (Exception e) {
            log.atError()
                .setMessage("Failed to delete bucket")
                .addKeyValue("action", "delete_bucket_failed")
                .addKeyValue("bucket_name", bucketName)
                .addKeyValue("error", e.getMessage())
                .setCause(e)
                .log();
        }
    }
}
