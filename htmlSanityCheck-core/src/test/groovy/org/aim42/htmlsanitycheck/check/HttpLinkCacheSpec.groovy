package org.aim42.htmlsanitycheck.check

import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.Instant

class HttpLinkCacheSpec extends Specification {

    @TempDir
    Path tmpDir

    def "empty cache returns empty lookup"() {
        given:
        def cache = new HttpLinkCache()

        expect:
        !cache.lookup("https://example.com/", Duration.ofDays(7), Instant.now()).isPresent()
        cache.size() == 0
        !cache.isDirty()
    }

    def "loading from a non-existent file yields an empty cache"() {
        when:
        def cache = HttpLinkCache.load(tmpDir.resolve("does-not-exist.tsv"))

        then:
        cache.size() == 0
    }

    def "lookup returns the entry within ttl, empty after expiry"() {
        given:
        def cache = new HttpLinkCache()
        def now = Instant.parse("2026-06-20T10:00:00Z")
        cache.recordIfCacheable("https://example.com/", 200, now)

        expect:
        cache.lookup("https://example.com/", Duration.ofDays(7), now.plusSeconds(60)).get().statusCode == 200
        !cache.lookup("https://example.com/", Duration.ofDays(7), now.plus(Duration.ofDays(8))).isPresent()
    }

    def "cacheability policy: cache #status -> #cacheable"() {
        expect:
        HttpLinkCache.isCacheable(status) == cacheable

        where:
        status || cacheable
        200    || true
        201    || true
        301    || true
        302    || true
        308    || true
        404    || true
        410    || true
        400    || true
        403    || false
        429    || false
        500    || false
        502    || false
        503    || false
        199    || false
        100    || false
    }

    def "recordIfCacheable ignores non-cacheable status codes"() {
        given:
        def cache = new HttpLinkCache()
        def now = Instant.now()

        when:
        cache.recordIfCacheable("https://throttled.example/", 429, now)
        cache.recordIfCacheable("https://down.example/", 503, now)

        then:
        cache.size() == 0
        !cache.isDirty()
    }

    def "round-trip via TSV file preserves all cacheable entries"() {
        given:
        def cache = new HttpLinkCache()
        def now = Instant.parse("2026-06-20T10:00:00Z")
        cache.recordIfCacheable("https://example.com/", 200, now)
        cache.recordIfCacheable("https://example.com/gone", 404, now)
        def file = tmpDir.resolve("http-link-cache.tsv")

        when:
        cache.save(file)
        def reloaded = HttpLinkCache.load(file)

        then:
        Files.exists(file)
        reloaded.size() == 2
        reloaded.lookup("https://example.com/", Duration.ofDays(7), now).get().statusCode == 200
        reloaded.lookup("https://example.com/gone", Duration.ofDays(7), now).get().statusCode == 404
    }

    def "save creates parent directories and is atomic via temp+rename"() {
        given:
        def cache = new HttpLinkCache()
        cache.recordIfCacheable("https://example.com/", 200, Instant.now())
        def file = tmpDir.resolve("nested/sub/dir/http-link-cache.tsv")

        when:
        cache.save(file)

        then:
        Files.exists(file)
        Files.list(file.getParent()).filter { it.toString().endsWith(".tmp") }.count() == 0
    }

    def "save is a no-op when not dirty"() {
        given:
        def cache = new HttpLinkCache()
        def file = tmpDir.resolve("never.tsv")

        when:
        cache.save(file)

        then:
        !Files.exists(file)
    }

    def "load skips corrupt lines and survives malformed file"() {
        given:
        def file = tmpDir.resolve("partly-broken.tsv")
        def content = [
                "# header",
                "1718823600\t200\thttps://good.example/",
                "garbage-line",
                "not-a-number\t200\thttps://bad.example/",
                "1718823601\t404\thttps://gone.example/"
        ].join("\n")
        Files.write(file, content.getBytes("UTF-8"))

        when:
        def cache = HttpLinkCache.load(file)

        then:
        cache.size() == 2
        cache.lookup("https://good.example/", Duration.ofDays(365 * 10), Instant.parse("2026-06-20T10:00:00Z")).isPresent()
        cache.lookup("https://gone.example/", Duration.ofDays(365 * 10), Instant.parse("2026-06-20T10:00:00Z")).isPresent()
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
