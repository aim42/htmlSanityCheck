package org.aim42.htmlsanitycheck.check;

import lombok.extern.slf4j.Slf4j;
import org.aim42.htmlsanitycheck.Configuration;
import org.aim42.htmlsanitycheck.collect.Finding;
import org.aim42.htmlsanitycheck.collect.SingleCheckResults;
import org.aim42.htmlsanitycheck.html.HtmlPage;
import org.aim42.htmlsanitycheck.tools.Web;
import org.aim42.net.TrustAllCertificates;

import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;


/**
 * Check html anchor href attributes
 *
 * @see <a href="https://www.w3schools.com/tags/att_a_href.asp">https://www.w3schools.com/tags/att_a_href.asp</a>
 */
@Slf4j
class BrokenHttpLinksChecker extends Checker {

    private static final Map<String, Integer> count = new HashMap<>();

    static {
        TrustAllCertificates.install();
    }

    // get the (configured) statusCodes, just syntactic sugar...
    private final Set<Integer> successCodes;
    private final Set<Integer> warningCodes;
    private final Set<Integer> errorCodes;
    // all href attributes with http(s) protocol,
    // including potential duplicates
    // need that to calculate "nrOfOccurrences"
    // the pure http/https-hrefs a set, duplicates are removed here
    private Set<String> hrefSet;
    private Set<Pattern> excludes;

    // issue #442: persistent cache for external http link checks
    private final boolean cacheEnabled;
    private final HttpLinkCache linkCache; // null when caching is disabled
    private final Path cacheFile;          // null when caching is disabled
    private final Duration cacheTtl;


    BrokenHttpLinksChecker(Configuration pConfig) {
        super(pConfig);

        errorCodes = getMyConfig().getHttpErrorCodes();
        warningCodes = getMyConfig().getHttpWarningCodes();
        successCodes = getMyConfig().getHttpSuccessCodes();
        setExcludes(getMyConfig().getExcludes());

        cacheEnabled = getMyConfig().isHttpLinkCacheEnabled();
        if (cacheEnabled) {
            cacheTtl = Duration.ofMinutes(ttlMinutesOrDefault(getMyConfig()));
            cacheFile = resolveCacheFile(getMyConfig());
            linkCache = HttpLinkCache.load(cacheFile);
            log.debug("http link cache enabled: {} entries loaded from {}", linkCache.size(), cacheFile);
        } else {
            cacheTtl = Duration.ZERO;
            cacheFile = null;
            linkCache = null;
        }
    }

    private static int ttlMinutesOrDefault(Configuration config) {
        Integer minutes = config.getHttpLinkCacheTtlMinutes();
        return (minutes != null && minutes > 0) ? minutes : 7 * 24 * 60;
    }

    private static Path resolveCacheFile(Configuration config) {
        File configured = config.getHttpLinkCacheFile();
        return configured != null ? configured.toPath() : CacheLocations.defaultHttpLinkCachePath();
    }

    @Override
    protected void initCheckingResultsDescription() {
        getCheckingResults().setWhatIsChecked("External Links Check");
        getCheckingResults().setSourceItemName("anchor href attribute");
        getCheckingResults().setTargetItemName("broken external link");

    }

    @Override
    protected SingleCheckResults check(final HtmlPage pageToCheck) {
        log.trace("Checking '{}'", pageToCheck.getFile());

        //get set of all a-tags "<a href=..." in html file,
        // restricted to http(s) links

        hrefSet = pageToCheck.getAllHttpHrefStringsAsSet();

        // if there's no internet, issue a general warning
        // but continue trying
        addWarningIfNoInternetConnection();

        checkAllHttpLinks();

        return getCheckingResults();

    }

    private void addWarningIfNoInternetConnection() {
        if (!Web.isInternetConnectionAvailable()) {
            getCheckingResults().setGeneralRemark("There seems to be a general problem with internet connectivity, all other checks for http/https links might yield incorrect results!");
        }
    }

    /**
     * check all http(s) links
     * TODO: use GPARS to check several links in parallel, as sequential checking might take too long
     **/
    private void checkAllHttpLinks() {
        // for all hrefSet check if the corresponding link is valid
        hrefSet.forEach(this::doubleCheckSingleHttpLink);
    }

    /**
     * Double-Check a single http(s) link:
     * Some servers don't accept head request and send errors like 403 or 405,
     * instead of 200.
     * Therefore, we double-check: in case of errors or warnings,
     * we try again with a GET, to get the "finalResponseCode" -
     * which we then categorize as success, error or warning
     */

    protected void doubleCheckSingleHttpLink(String href) {
        // Check if the href matches any of the regular expressions in the exclude set
        if (excludes != null) {
            log.debug("Checking excludes '{}' for '{}'", excludes, href);
            for (Pattern pattern : excludes) {
                log.trace("Checking pattern '{}' for '{}'", pattern, href);
                if (pattern.matcher(href).matches()) {
                    // Skip checking this URL
                    return;
                }
            }
        }
        // bookkeeping:
        getCheckingResults().incNrOfChecks();
        if (count.containsKey(href)) {
            count.put(href, count.get(href) + 1);
            log.trace("Link to '{}' checked again ({} times)", href, count.get(href));
            return;
        } else {
            count.put(href, 1);
        }

        try {
            URL url = new URL(href);
            checkIfLocalhostURL(url, href);
            checkIfIPAddress(url, href);
            checkHttpLinkWithRetry(url, href);
        } catch (MalformedURLException exception) {
            Finding malformedURLFinding = new Finding("malformed URL exception with href=" + href);
            getCheckingResults().addFinding(malformedURLFinding);
        }
    }

    private void checkHttpLinkWithRetry(URL url, String href) {
        // issue #442: skip the network round-trip if we have a fresh cached result
        if (cacheEnabled) {
            Optional<HttpLinkCacheEntry> cached = linkCache.lookup(href, cacheTtl, Instant.now());
            if (cached.isPresent()) {
                log.trace("http link cache hit for '{}': {}", href, cached.get().getStatusCode());
                reproduceFindingFromCache(href, cached.get().getStatusCode());
                return;
            }
        }

        String problem;
        try {
            HttpURLConnection firstConnection = getNewURLConnection(url);

            // try to connect
            firstConnection.connect();
            int responseCode = firstConnection.getResponseCode();

            // issues 218 and 219: some web servers respond with 403 or 405
            // when given HEAD requests. Therefore, try to GET
            if (successCodes.contains(responseCode)) {
                recordInCache(href, responseCode);
                return;
            }
            // issue 244: special case for redirects
            // thanks to https://stackoverflow.com/questions/39718059/read-from-url-in-groovy-with-redirect
            else if (Web.HTTP_REDIRECT_CODES.contains(responseCode)) {
                String newLocation;
                if (firstConnection.getHeaderField("Location") != null) {
                    newLocation = firstConnection.getHeaderField("Location");

                    problem = String.format("Warning: %s returned statuscode %d, new location: %s", href, responseCode, newLocation);
                    getCheckingResults().addFinding(new Finding(problem));
                }
                recordInCache(href, responseCode);
            }
            // in case of errors or warnings,
            // try again with GET.
            else {
                HttpURLConnection secondConnection = getNewURLConnection(url);
                secondConnection.setRequestMethod("GET");
                int finalResponseCode = secondConnection.getResponseCode();
                secondConnection.disconnect();

                if (successCodes.contains(finalResponseCode)) {
                    recordInCache(href, finalResponseCode);
                    return;
                }
                // issue 219: some servers (e.g. w3.org, amazon, linux.die.net) answer
                // automated HEAD *and* GET requests with 403 (Forbidden) or 405
                // (Method Not Allowed), although the link is perfectly valid in a
                // browser. A 403/405 that even persists for the GET retry is therefore
                // very likely a false positive (bot protection / disallowed method),
                // not a broken link, and must NOT be reported as broken.
                if (finalResponseCode == HttpURLConnection.HTTP_FORBIDDEN
                        || finalResponseCode == HttpURLConnection.HTTP_BAD_METHOD) {
                    log.info("Ignoring statuscode {} for '{}' (issue 219: likely bot/HEAD protection, not a broken link)",
                            finalResponseCode, href);
                    return;
                }
                if (warningCodes.contains(finalResponseCode)) {
                    problem = "Warning:";
                } else if (errorCodes.contains(finalResponseCode)) {
                    problem = "Error:";
                } else {
                    problem = "Error: Unknown or unclassified response code:";
                }

                // issue #270: surface the HTTP response message (reason phrase) next
                // to the status code, where the server provides one, for easier diagnosis
                String responseMessage = firstConnection.getResponseMessage();
                if (responseMessage != null && !responseMessage.isEmpty()) {
                    problem += String.format(" %s returned statuscode %d (%s).", href, responseCode, responseMessage);
                } else {
                    problem += String.format(" %s returned statuscode %d.", href, responseCode);
                }
                getCheckingResults().addFinding(new Finding(problem));
                recordInCache(href, finalResponseCode);
            }

            // cleanup firstConnection
            firstConnection.disconnect();
        } catch (UnknownHostException exception) {
            // issue #270: retain the exception detail (class + message) instead of
            // dropping it, so the finding explains *why* the host is unknown
            Finding unknownHostFinding = new Finding(
                    String.format("Unknown host with href=%s (%s)", href, exception));
            getCheckingResults().addFinding(unknownHostFinding);
        } catch (IOException exception) {
            Finding someException = new Finding("exception " + exception + " with href=" + href);
            getCheckingResults().addFinding(someException);
        }
    }

    private void recordInCache(String href, int statusCode) {
        if (cacheEnabled) {
            linkCache.recordIfCacheable(href, statusCode, Instant.now());
        }
    }

    /**
     * Re-create the finding for a cached status code, mirroring the live
     * categorization. Redirect targets are not cached, so a cached 3xx yields
     * only a generic redirect warning (without the new location).
     */
    private void reproduceFindingFromCache(String href, int statusCode) {
        if (successCodes.contains(statusCode)) {
            return;
        }
        String problem;
        if (Web.HTTP_REDIRECT_CODES.contains(statusCode)) {
            problem = String.format("Warning: %s returned statuscode %d, redirect (cached).", href, statusCode);
        } else if (warningCodes.contains(statusCode)) {
            problem = String.format("Warning: %s returned statuscode %d.", href, statusCode);
        } else if (errorCodes.contains(statusCode)) {
            problem = String.format("Error: %s returned statuscode %d.", href, statusCode);
        } else {
            problem = String.format("Error: Unknown or unclassified response code: %s returned statuscode %d.", href, statusCode);
        }
        getCheckingResults().addFinding(new Finding(problem));
    }

    /**
     * Persist the http link cache once, after all pages have been checked.
     */
    @Override
    public void finishRun() {
        if (cacheEnabled && linkCache != null) {
            linkCache.save(cacheFile);
            log.debug("http link cache saved to {} ({} entries)", cacheFile, linkCache.size());
        }
    }

    private HttpURLConnection getNewURLConnection(URL url) throws IOException {

        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("HEAD");

        // httpConnectionTimeout is a configuration parameter
        // that defaults to 5000 (msec)
        connection.setConnectTimeout(
                getMyConfig().getHttpConnectionTimeout()
        );

        // to avoid nasty 403 errors (forbidden), we set a referrer and user-agent
        //
        connection.setRequestProperty("Referer", "https://aim42.org");
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (X11; Linux i686; rv:10.0) Gecko/20100101 Firefox/10.0");

        // TODO followRedirects should be a configuration parameter that defaults to false

        return connection;
    }

    // if configured, ip addresses in URLs yield warnings
    void checkIfIPAddress(URL url, String href) {
        if (!getMyConfig().isIgnoreIPAddresses()) {
            String host = url.getHost();

            if (host.matches("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}")) {
                Finding localhostWarning = new Finding("Warning: numerical urls (ip address) indicate a suspicious environment dependency: href=" + href);
                getCheckingResults().addFinding(localhostWarning);
            }
        }
    }

    // if configured, localhost-URLs yield warnings!
    void checkIfLocalhostURL(URL url, String href) {
        if (!getMyConfig().isIgnoreLocalhost()) {
            String host = url.getHost();
            if (("localhost".equals(host)) || host.startsWith("127.0.0")) {
                Finding localhostWarning = new Finding("Warning: localhost urls indicate a suspicious environment dependency: href=" + href);
                getCheckingResults().addFinding(localhostWarning);
            }
        }
    }

    private void setExcludes(Set<Pattern> excludes) {
        this.excludes = excludes != null ? excludes : new HashSet<>();
    }
}

/*========================================================================
  Copyright Gernot Starke and aim42 contributors

 Licensed under the Apache License, Version 2.0 (the "License");
 you may not use this file except in compliance with the License.
 You may obtain a copy of the License at

 http://www.apache.org/licenses/LICENSE-2.0

 Unless required by applicable law or agreed to in writing, software
 distributed under the License is distributed on an
 "AS IS" BASIS,WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 either express or implied.
 See the License for the specific language governing permissions and
 limitations under the License.
 ========================================================================*/

