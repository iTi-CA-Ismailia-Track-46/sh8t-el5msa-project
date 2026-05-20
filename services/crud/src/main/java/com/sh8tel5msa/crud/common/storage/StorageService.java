package com.sh8tel5msa.crud.common.storage;

import static net.logstash.logback.argument.StructuredArguments.kv;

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
                        "Failed to delete bucket object",
                        kv("action", "delete_bucket_object_failed"),
                        kv("bucket_name", bucketName),
                        kv("object_name", error.objectName()),
                        kv("error", error.message())
                    );
                }
                log.info(
                    "Emptied bucket objects",
                    kv("action", "delete_bucket_objects_success"),
                    kv("bucket_name", bucketName),
                    kv("count", objectsToDelete.size())
                );
            }

            minioClient.removeBucket(
                RemoveBucketArgs.builder().bucket(bucketName).build()
            );

            log.info(
                "Deleted bucket",
                kv("action", "delete_bucket_success"),
                kv("bucket_name", bucketName)
            );
        } catch (Exception e) {
            log.error(
                "Failed to delete bucket",
                kv("action", "delete_bucket_failed"),
                kv("bucket_name", bucketName),
                kv("error", e.getMessage())
            );
        }
    }
}
