package com.zllcy.readwrite;

import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** 用原子重命名发布完整请求，主窗口初始化期间收到的请求也会保留。 */
final class OpenRequests {
    private OpenRequests() {}

    static void send(Path home, String[] args) throws IOException {
        List<String> paths = new ArrayList<>();
        for (String arg : args) {
            if (arg.isBlank() || arg.startsWith("-")) continue;
            try {
                paths.add(Path.of(arg).toAbsolutePath().toString());
            } catch (InvalidPathException ignored) {
                // 与 MainWindow.openStartupTargets 保持一致。
            }
        }
        Path temp = Files.createTempFile(home, "open-", ".tmp");
        try {
            Files.write(temp, paths);
            Files.move(temp, temp.resolveSibling(temp.getFileName() + ".ready"),
                    StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    static Thread listen(Path home, Consumer<List<String>> receive) {
        return Thread.startVirtualThread(() -> {
            try (var watcher = home.getFileSystem().newWatchService()) {
                home.register(watcher, StandardWatchEventKinds.ENTRY_CREATE);
                while (!Thread.currentThread().isInterrupted()) {
                    try (var requests = Files.newDirectoryStream(home, "open-*.tmp.ready")) {
                        for (Path request : requests) {
                            try {
                                var paths = Files.readAllLines(request);
                                Files.delete(request);
                                receive.accept(paths);
                            } catch (IOException e) {
                                e.printStackTrace();
                            }
                        }
                    }
                    WatchKey key = watcher.take();
                    key.pollEvents();
                    if (!key.reset()) break;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
    }
}
