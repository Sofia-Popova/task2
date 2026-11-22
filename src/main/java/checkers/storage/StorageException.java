package checkers.storage;

/** Если файл повреждён или содержит недопустимое состояние партии */
public class StorageException extends RuntimeException {

    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}