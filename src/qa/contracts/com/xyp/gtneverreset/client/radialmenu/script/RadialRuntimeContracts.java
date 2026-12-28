package com.xyp.gtneverreset.client.radialmenu.script;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicInteger;

import com.xyp.gtneverreset.client.radialmenu.profile.ProfileStorage;

public final class RadialRuntimeContracts {

    public static void main(String[] args) throws IOException {
        coroutineBudgetCallback();
        Path directory = Files.createTempDirectory("gtnr-radial-contracts-");
        try {
            ProfileStorage.init(directory.toFile());
            Path root = ProfileStorage.rootDir()
                .toPath();
            Path destination = root.resolve("contract-profile.json");
            ProfileStorage.writeAtomically(destination.toFile(), "previous");
            ProfileStorage.writeAtomically(destination.toFile(), "replacement");
            require(
                Files.readString(destination)
                    .equals("replacement"),
                "atomic overwrite did not publish the new file");

            ScriptStore.set("order", "first");
            ScriptStore.flush();
            Path storage = root.resolve("script-store.json");
            require(
                Files.readString(storage)
                    .contains("first"),
                "script state was not saved");

            for (int i = 1; i < 20; i++) {
                ScriptStore.set("order", "update-" + i);
                ScriptStore.tick(true);
            }
            require(
                Files.readString(storage)
                    .contains("first"),
                "running script rewrote the store on every tick");
            ScriptStore.tick(true);
            require(
                Files.readString(storage)
                    .contains("update-19"),
                "coalesced flush lost the last update");
            ScriptStore.set("order", "finished");
            ScriptStore.tick(false);
            require(
                Files.readString(storage)
                    .contains("finished"),
                "last script did not flush immediately");

            Files.delete(storage);
            Files.createDirectory(storage);
            Path sentinel = Files.writeString(storage.resolve("unchanged"), "original");
            ScriptStore.set("order", "pending");
            ScriptStore.flush();
            ScriptStore.reload();
            require(
                Files.readString(sentinel)
                    .equals("original"),
                "failed overwrite touched the existing destination");
            require("pending".equals(ScriptStore.get("order")), "failed flush let reload discard unsaved script state");
            try (var paths = Files.list(root)) {
                require(
                    paths.noneMatch(
                        path -> path.getFileName()
                            .toString()
                            .startsWith(".radial-save-")),
                    "failed overwrite left its temporary file behind");
            }
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder())
                    .toList()) Files.delete(path);
            }
        }
        System.out.println("Radial runtime contracts passed");
    }

    private static void coroutineBudgetCallback() {
        Thread parent = Thread.currentThread();
        var nestedInstructions = new AtomicInteger();
        var globals = ScriptSandbox
            .newGlobals(() -> { if (Thread.currentThread() != parent) nestedInstructions.incrementAndGet(); });
        var result = globals.load("""
            local task = coroutine.create(function() return 42 end)
            return coroutine.resume(task)
            """, "coroutine-contract")
            .invoke();
        require(
            result.arg1()
                .toboolean()
                && result.arg(2)
                    .checkint() == 42,
            "ordinary coroutine returned the wrong result");
        require(nestedInstructions.get() > 0, "nested coroutine did not reach the shared instruction callback");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
