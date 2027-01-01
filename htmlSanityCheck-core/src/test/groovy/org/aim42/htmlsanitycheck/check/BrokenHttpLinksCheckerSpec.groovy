package org.aim42.htmlsanitycheck.check

import org.aim42.htmlsanitycheck.Configuration
import org.aim42.htmlsanitycheck.collect.SingleCheckResults
import org.aim42.htmlsanitycheck.html.HtmlConst
import org.aim42.htmlsanitycheck.html.HtmlPage
import org.wiremock.integrations.testcontainers.WireMockContainer
import spock.lang.Shared
import spock.lang.Specification
import spock.lang.TempDir
import spock.lang.Unroll

import java.lang.reflect.Field
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import java.util.regex.Pattern

// see end-of-file for license information
class BrokenHttpLinksCheckerSpec extends Specification {

    Checker brokenHttpLinksChecker
    HtmlPage htmlPage

    private Configuration myConfig
    static private int port

    @TempDir
    Path tmpDir

    @Shared
    WireMockContainer wireMockServer = new WireMockContainer("wiremock/wiremock:3.9.1-1")
            .withMappingFromResource("mappings.json")
            .withExposedPorts(8080)

    /** executed once before all specs are executed **/
    def setupSpec() {
        wireMockServer.start()
        port = wireMockServer.getMappedPort(8080)
    }

    /* executed before every single spec */
    def setup() {
        // reset the checker's static per-run dedup map so each test starts fresh
        // (otherwise a href checked by an earlier test is skipped here)
        resetStaticLinkCount()
        // disable the http link cache (issue #442) so these tests stay hermetic
        // and always exercise the live network path against WireMock
        myConfig = Configuration.builder().httpLinkCacheEnabled(false).build()
        // The link tests below address the local WireMock container via localhost.
        // The checker flags localhost/127.0.0.1 as a suspicious environment dependency,
        // so suppress that warning for the common case; the dedicated localhost-warning
        // test uses its own configuration with the warning enabled.
        myConfig.ignoreLocalhost = true
        brokenHttpLinksChecker = new BrokenHttpLinksChecker(myConfig)
    }

    private static void resetStaticLinkCount() {
        Field countField = BrokenHttpLinksChecker.getDeclaredField("count")
        countField.setAccessible(true)
        ((Map) countField.get(null)).clear()
    }

    /** executed once after all specs are executed **/
    def cleanupSpec() {
        wireMockServer.stop()
    }

    def "empty page has no errors"() {
        given: "an empty HTML page"
        String HTML = """$HtmlConst.HTML_HEAD $HtmlConst.HTML_END """
        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "no checks are performed"
        collector.nrOfItemsChecked == 0

        and: "no error is found (aka: checkingResult is empty"
        collector.nrOfProblems() == 0
    }

    def "one syntactically correct http URL is ok"() {
        given: "an HTML page with a single correct anchor/link"
        String HTML = """$HtmlConst.HTML_HEAD 
                <a href="http://localhost:$port">google</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "a single item is checked"
        collector.nrOfItemsChecked == 1

        and: "the result is ok"
        collector.nrOfProblems() == 0
    }

    def "regression for issue 272"(String goodUrl) {
        given: "an HTML page with a single correct anchor/link"
        String HTML = """$HtmlConst.HTML_HEAD 
                <a href="${goodUrl}">url that lead to unknown host</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "Douglas Cayers url is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "a single item is checked"
        collector.nrOfItemsChecked == 1

        and: "the result is ok"
        collector.nrOfProblems() == 0

        where:
        goodUrl << ["http://localhost:$port/junit4",
                    "http://localhost:$port/plume-util",
                    "http://localhost:$port/cpacheco"
        ]
    }

    def "single bad link is identified as problem"() {
        given: "an HTML page with a single (bad) link"
        String badhref = "http://localhost:$port/ui98jfuhenu87djch"
        String HTML = """$HtmlConst.HTML_HEAD 
                <a href="${badhref}">nonexisting arc42 link</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "then collector contains the appropriate error message"
        collector.findings[0].whatIsTheProblem.contains(badhref)
    }

    /**
     * regression for weird behavior of certain Amazon.com links,
     * where HEAD requests are always answered with 405 instead of 200...
     */
    def "amazon does not deliver 405 statuscode for links that really exist"() {
        given: "an HTML page with a single (good) amazon link"
        String goodAmazonLink = "http://localhost:$port/dp/B01A2QL9SS"
        String HTML = """$HtmlConst.HTML_HEAD 
                <a href="${goodAmazonLink}">Amazon</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "a single item is checked"
        collector.nrOfItemsChecked == 1

        and: "the result is ok"
        collector.nrOfProblems() == 0
    }

    def "bad amazon link is identified as problem"() {
        given: "an HTML page with a single (bad) amazon link whose server answers 503"
        // issue #316: this case used to point at the live www.amazon.com, which
        // answers 503 in GitHub CI but 200 + captcha locally (and varies by
        // User-Agent), so the test passed in CI and failed locally. It now points
        // at a WireMock-stubbed endpoint that deterministically returns 503.
        String badAmazonLink = "http://localhost:$port/503"
        String HTML = """$HtmlConst.HTML_HEAD
                <a href="${badAmazonLink}">Amazon</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "then collector contains the appropriate error message"
        collector.findings[0].whatIsTheProblem.contains(badAmazonLink)
    }

    @Unroll
    def 'bad link #badLink is recognized as such'() {
        given: "an HTML page with a single (broken) link"
        String goodURL = "http://localhost:$port/${badLink}"
        String HTML = """$HtmlConst.HTML_HEAD 
                <a href="${goodURL}">${badLink}</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "then collector contains one error message"
        collector.getFindings().size() == 1

        where:

        // note: 403 and 405 are intentionally NOT listed here - see the
        // regression test for issue 219 below, where they must NOT be reported
        // as broken links.
        badLink << [400, 401, 404, 406, 408, 409, 410, 429, 431, 500, 501, 502, 504, 505, 506, 507]
    }

    def 'redirects are recognized and their new location is contained in warning message'() {
        given: "the old arc42 (http!) page "
        String HTML = """$HtmlConst.HTML_HEAD 
                <a href="http://localhost:$port/old"></a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "then collector contains one error message"
        collector.getFindings().size() == 1

        collector?.getFindings()?.first()?.whatIsTheProblem?.contains("https://arc42.de")
    }

    /**
     * guys from OpenRepose (https://github.com/rackerlabs/gradle-linkchecker-plugin/) came up with the
     * corner-case of "localhost" and "127.0.0.1"
     */
    def "urls with localhost leads to errors due to suspicious dependency to environment"() {
        // todo
        given: "HTML page with localhost url"
        String HTML = """$HtmlConst.HTML_HEAD
                         <a href="http://localhost:9001/">localhost</a>
                         $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        and: "a checker that does NOT ignore localhost, so the suspicious-dependency warning fires"
        Configuration localhostConfig = new Configuration()
        BrokenHttpLinksChecker localhostChecker = new BrokenHttpLinksChecker(localhostConfig)

        when: "page is checked"
        SingleCheckResults collector = localhostChecker.performCheck(htmlPage)

        then: "warning is given"

        collector?.getFindings()?.first()?.whatIsTheProblem?.contains("Warning")
        collector?.getFindings()?.first()?.whatIsTheProblem?.contains("suspicious")
    }

    def 'excludes are not checked'() {
        given: "HTML page with excludes"
        String HTML = """$HtmlConst.HTML_HEAD
                         <a href="http://exclude-this-host.com:8080">Excluded HOST</a>
                         <a href="https://exclude-this-host.com">Excluded HOST</a>
                         <a href="https://exclude-this-host.org:9090">Excluded HOST</a>
                         <a href="https://exclude-also-this-host.org">Excluded HOST</a>

                         <a href="http://exclude-this-url.com/page">Excluded URL</a>
                         <a href="http://exclude-this-url.org:8443/page">Excluded URL</a>
                         <a href="http://exclude-also-this-url.com/page">Excluded URL</a>
                         <a href="http://exclude-also-this-url.com:7070/page">Excluded URL</a>
                         $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)
        Set<Pattern> excludes = [Pattern.compile("(http|https)://exclude-this-(host|url).*(:\\d+)?(/.+)?"),
                                 Pattern.compile("(http|https)://exclude-also-this-(host|url).(com|org)(:\\d+)?(/.+)?")]
        Configuration config = Configuration.builder().excludes(excludes).httpLinkCacheEnabled(false).build()
        BrokenHttpLinksChecker brokenHttpLinksChecker = new BrokenHttpLinksChecker(config)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "no findings are reported"
        collector.getFindings().isEmpty()
    }

    def 'check same URLs only once'() {
        given: "HTML pages with same targets"
        String goodAmazonLink = "http://localhost:$port/dp/B01A2QL9SS"
        String HTML = """$HtmlConst.HTML_HEAD 
                <a href="${goodAmazonLink}">Amazon</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page (including URL) is checked"
        brokenHttpLinksChecker.performCheck(htmlPage)

        and: "page (including URL) is checked again"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "a single item is checked"
        collector.nrOfItemsChecked == 1

        and: "the result is still ok (but coverage should be increased)"
        collector.nrOfProblems() == 0
    }

    def 'check URL with IP'() {
        given: "IP based URL"
        String href = "http://10.1.2.3"
        URL url = new URL(href)

        brokenHttpLinksChecker.setCheckingResults(new SingleCheckResults())

        when: "URL with IP is checked"
        brokenHttpLinksChecker.checkIfIPAddress(url, href)

        then: "the result contains a warning"
        brokenHttpLinksChecker.getCheckingResults().nrOfProblems() == 1
    }

    @Unroll
    def "Some URLs return undefined returns or warnings"() {
        given: "An HTML page with a single dubious anchor/link"
        String HTML = """$HtmlConst.HTML_HEAD 
                <a href="${link}">the link</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "a single item is checked"
        collector.nrOfItemsChecked == 1

        and: "the result is not ok"
        collector.findings.get(0).whatIsTheProblem.startsWith(result)

        where:
        link                                     | result
        "http://localhost:$port/dubious"          | "Warning"
        "http://localhost:$port/undef-returncode" | "Error"
    }

    /**
     * Regression for issue 219 "avoid bad 403 and 405 results":
     * some servers (w3.org, amazon, linux.die.net, ...) answer automated
     * HEAD and GET requests with 403 (Forbidden) or 405 (Method Not Allowed),
     * although the link is perfectly valid in a browser. Such persistent
     * 403/405 responses are false positives and must NOT be reported as broken
     * links (otherwise e.g. hsc's own self-check fails on valid links).
     *
     * @see <a href="https://github.com/aim42/htmlSanityCheck/issues/219">Issue 219</a>
     */
    @Unroll
    def "regression 219: persistent statuscode #statusCode is not reported as broken"() {
        given: "an HTML page with a link to a server that always answers with #statusCode"
        String href = "http://localhost:$port/$statusCode"
        String HTML = """$HtmlConst.HTML_HEAD
                <a href="${href}">valid link behind bot/HEAD protection</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "a single item is checked"
        collector.nrOfItemsChecked == 1

        and: "the link is NOT reported as a problem"
        collector.nrOfProblems() == 0

        where:
        statusCode << [403, 405]
    }

    /**
     * Issue #270: a broken link that yields an http status code should surface
     * the server's response message (reason phrase) next to the status code,
     * so the finding carries a diagnostic hint instead of a bare number.
     *
     * @see <a href="https://github.com/aim42/htmlSanityCheck/issues/270">Issue 270</a>
     */
    def "finding for a broken link surfaces the http response message next to the status code"() {
        given: "an HTML page with a link to a 400 (Bad Request) endpoint"
        String badhref = "http://localhost:$port/400"
        String HTML = """$HtmlConst.HTML_HEAD
                <a href="${badhref}">bad request</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "exactly one finding is reported"
        collector.findings.size() == 1

        and: "the finding contains the href, the status code and the reason phrase"
        String problem = collector.findings[0].whatIsTheProblem
        problem.contains(badhref)
        problem.contains("400")
        problem.contains("Bad Request")
    }

    /**
     * Issue #270: an unknown (non-resolvable) host used to produce a bare
     * "Unknown host with href=..." message, dropping the exception entirely.
     * The finding must now retain the exception detail (class + message).
     *
     * @see <a href="https://github.com/aim42/htmlSanityCheck/issues/270">Issue 270</a>
     */
    def "finding for an unknown host retains the host and the exception detail"() {
        given: "an HTML page linking to a non-resolvable host (.invalid TLD, RFC 2606)"
        String badHost = "http://this-host-does-not-exist-270.invalid/"
        String HTML = """$HtmlConst.HTML_HEAD
                <a href="${badHost}">unknown host</a>
                $HtmlConst.HTML_END """

        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        SingleCheckResults collector = brokenHttpLinksChecker.performCheck(htmlPage)

        then: "exactly one finding is reported"
        collector.findings.size() == 1

        and: "the finding names the unknown host and keeps the exception detail"
        String problem = collector.findings[0].whatIsTheProblem
        problem.contains("Unknown host")
        problem.contains(badHost)
        problem.contains("UnknownHostException")
    }

    // issue #442: http link cache integration

    private BrokenHttpLinksChecker cachingChecker(Path cacheFile) {
        Configuration config = Configuration.builder()
                .httpLinkCacheEnabled(true)
                .httpLinkCacheFile(cacheFile.toFile())
                .build()
        // these tests address the local WireMock container via localhost;
        // suppress the suspicious-localhost warning so it does not add findings
        config.ignoreLocalhost = true
        return new BrokenHttpLinksChecker(config)
    }

    def "http link cache: a successful check is persisted on finishRun"() {
        given: "a checker with caching enabled, pointing at a temp cache file"
        Path cacheFile = tmpDir.resolve("http-link-cache.tsv")
        BrokenHttpLinksChecker checker = cachingChecker(cacheFile)
        String good = "http://localhost:$port/junit4"
        htmlPage = new HtmlPage("""$HtmlConst.HTML_HEAD <a href="${good}">g</a> $HtmlConst.HTML_END """)

        when: "the page is checked and the run is finished"
        checker.performCheck(htmlPage)
        checker.finishRun()

        then: "the cache file was written and contains the checked url"
        Files.exists(cacheFile)
        cacheFile.toFile().text.contains(good)
    }

    def "http link cache: a fresh cached status short-circuits the network"() {
        given: "a pre-populated cache marking a would-be-good url as 404"
        Path cacheFile = tmpDir.resolve("http-link-cache.tsv")
        String url = "http://localhost:$port/junit4"
        long nowSec = Instant.now().epochSecond
        cacheFile.toFile().text = "# htmlSanityCheck http-link-cache v1\n${nowSec}\t404\t${url}\n"
        BrokenHttpLinksChecker checker = cachingChecker(cacheFile)
        htmlPage = new HtmlPage("""$HtmlConst.HTML_HEAD <a href="${url}">g</a> $HtmlConst.HTML_END """)

        when: "the page is checked"
        SingleCheckResults collector = checker.performCheck(htmlPage)

        then: "the finding comes from the cached 404, not from the live (200) response"
        collector.findings.size() == 1
        collector.findings[0].whatIsTheProblem.contains("404")
    }

    def "http link cache: an expired entry is ignored and re-checked live"() {
        given: "a cache entry older than the default TTL marking a good url as 404"
        Path cacheFile = tmpDir.resolve("http-link-cache.tsv")
        String url = "http://localhost:$port/junit4"
        long staleSec = Instant.now().minus(Duration.ofDays(8)).epochSecond
        cacheFile.toFile().text = "# htmlSanityCheck http-link-cache v1\n${staleSec}\t404\t${url}\n"
        BrokenHttpLinksChecker checker = cachingChecker(cacheFile)
        htmlPage = new HtmlPage("""$HtmlConst.HTML_HEAD <a href="${url}">g</a> $HtmlConst.HTML_END """)

        when: "the page is checked"
        SingleCheckResults collector = checker.performCheck(htmlPage)

        then: "the stale cache entry is ignored and the live check reports no problem"
        collector.nrOfProblems() == 0
    }


}

/************************************************************************
 * This is free software - without ANY guarantee!
 *
 *
 * Copyright Dr. Gernot Starke, arc42.org
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 *********************************************************************** */