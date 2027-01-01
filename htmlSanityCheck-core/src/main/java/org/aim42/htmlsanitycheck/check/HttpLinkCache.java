package org.aim42.htmlsanitycheck.check;

import lombok.extern.slf4j.Slf4j;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
public class HttpLinkCache {

    private static final String HEADER = "# htmlSanityCheck http-link-cache v1";

    // Status codes that look like throttling / transient blocking; we re-check next run.
    private static final Set<Integer> NON_CACHEABLE_STATUS =
            Collections.unmodifiableSet(new HashSet<>(Arrays.asList(403, 429)));

    private final Map<String, HttpLinkCacheEntry> entries = new ConcurrentHashMap<>();
    private boolean dirty = false;

    public HttpLinkCache() {
    }

    public static HttpLinkCache load(Path file) {
        HttpLinkCache cache = new HttpLinkCache();
        if (file == null || !Files.exists(file)) {
            return cache;
        }
        try (Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
            lines.forEach(line -> parseLine(line, cache.entries));
        } catch (IOException e) {
            log.warn("Failed to load HTTP link cache from {}: {}", file, e.getMessage());
        }
        return cache;
    }

    private static void parseLine(String line, Map<String, HttpLinkCacheEntry> sink) {
        if (line.isEmpty() || line.charAt(0) == '#') {
            return;
        }
        String[] parts = line.split("\t", 3);
        if (parts.length != 3) {
            return;
        }
        try {
            Instant ts = Instant.ofEpochSecond(Long.parseLong(parts[0]));
            int status = Integer.parseInt(parts[1]);
            sink.put(parts[2], new HttpLinkCacheEntry(status, ts));
        } catch (NumberFormatException ignored) {
            // skip corrupt line
        }
    }

    public Optional<HttpLinkCacheEntry> lookup(String url, Duration ttl, Instant now) {
        HttpLinkCacheEntry entry = entries.get(url);
        if (entry == null) {
            return Optional.empty();
        }
        if (Duration.between(entry.getLastChecked(), now).compareTo(ttl) > 0) {
            return Optional.empty();
        }
        return Optional.of(entry);
    }

    public static boolean isCacheable(int statusCode) {
        if (statusCode < 200 || statusCode >= 500) {
            return false;
        }
        return !NON_CACHEABLE_STATUS.contains(statusCode);
    }

    public void recordIfCacheable(String url, int statusCode, Instant now) {
        if (!isCacheable(statusCode)) {
            return;
        }
        entries.put(url, new HttpLinkCacheEntry(statusCode, now));
        dirty = true;
    }

    public void save(Path file) {
        if (!dirty || file == null) {
            return;
        }
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path tmp = Files.createTempFile(
                    parent != null ? parent : Paths.get("."),
                    file.getFileName().toString(),
                    ".tmp");
            try {
                writeAll(tmp);
                try {
                    Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ame) {
                    Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                }
                dirty = false;
            } finally {
                Files.deleteIfExists(tmp);
            }
        } catch (IOException e) {
            log.warn("Failed to save HTTP link cache to {}: {}", file, e.getMessage());
        }
    }

    private void writeAll(Path tmp) throws IOException {
        List<String> snapshot = entries.entrySet().stream()
                .map(e -> e.getValue().getLastChecked().getEpochSecond() + "\t"
                        + e.getValue().getStatusCode() + "\t"
                        + e.getKey())
                .sorted()
                .collect(Collectors.toList());
        try (BufferedWriter writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            writer.write(HEADER);
            writer.write('\n');
            for (String s : snapshot) {
                writer.write(s);
                writer.write('\n');
            }
        }
    }

    public int size() {
        return entries.size();
    }

    public boolean isDirty() {
        return dirty;
    }
}

/*======================================================================
 Copyright Gernot Starke and aim42 contributors

 Licensed under the Apache License, Version 2.0 (the "License");
 you may not use this file except in compliance with the License.
 You may obtain a copy of the License at

 http://www.apache.org/licenses/LICENSE-2.0

 Unless required by applicable law or agreed to in writing, software
 distributed under the License is distributed on an
 "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 either express or implied.
 See the License for the specific language governing permissions and
 limitations under the License.
 ======================================================================*/
