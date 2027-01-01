package org.aim42.htmlsanitycheck;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import org.aim42.htmlsanitycheck.check.AllCheckers;
import org.aim42.htmlsanitycheck.check.Checker;
import org.aim42.htmlsanitycheck.tools.Web;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Handles (and can verify) configuration options.
 * <p>
 * Ideas for additional config options:
 * ------------------------------------
 * - verbosity level on console during checks
 * - exclusion lists for hosts or particular URLs
 */
@Getter
@Builder
@AllArgsConstructor
@ToString
@Slf4j
public class Configuration {

    /**
     * Defines the output style for JUnit XML reports.
     * <p>
     * This configuration option controls how JUnit XML report files are organized
     * in the output directory.
     *
     * @since 2.0.0
     */
    public enum JunitOutputStyle {
        /**
         * Flat file structure where all JUnit XML reports are stored in a single directory.
         * The entire file path is encoded into the filename using underscores.
         * <p>
         * Example: {@code build/test-results/htmlchecks/TEST-unit-html-_docs_guide_installation.xml}
         * <p>
         * This is the default for backwards compatibility, but may fail with
         * "File name too long" errors for deeply nested directory structures.
         */
        FLAT,

        /**
         * Hierarchical directory structure where JUnit XML reports are organized
         * in subdirectories that mirror the source file structure.
         * <p>
         * Example: {@code build/test-results/htmlchecks/docs/guide/TEST-installation.xml}
         * <p>
         * This avoids filename length issues and provides more intuitive organization.
         * Recommended for projects with deeply nested directory structures.
         *
         * @see <a href="https://github.com/aim42/htmlSanityCheck/issues/405">Issue 405</a>
         */
        HIERARCHICAL
    }

    Set<File> sourceDocuments;
    File sourceDir;
    File checkingResultsDir;
    File junitResultsDir;
    @Builder.Default
    Boolean consoleReport = false;
    @Builder.Default
    Boolean failOnErrors = true;
    @Builder.Default
    Integer httpConnectionTimeout = 5000;
    @Getter(AccessLevel.NONE)
    @Builder.Default
    Boolean ignoreLocalhost = false;
    @Getter(AccessLevel.NONE)
    @Builder.Default
    Boolean ignoreIPAddresses = false;
    @Builder.Default
    Set<Pattern> excludes = new HashSet<>();
    @Builder.Default
    Set<String> indexFilenames = defaultIndexFilenames();
    @Builder.Default
    JunitOutputStyle junitOutputStyle = JunitOutputStyle.FLAT;
    // issue #442: persistent cache for external http link checks
    @Getter(AccessLevel.NONE)
    @Builder.Default
    Boolean httpLinkCacheEnabled = true;
    // time-to-live in minutes; default one week (7 * 24 * 60)
    @Builder.Default
    Integer httpLinkCacheTtlMinutes = 7 * 24 * 60;
    // null => use the OS-specific default location, see CacheLocations
    File httpLinkCacheFile;

    /*
     * Explanation for configuring http status codes:
     * The standard http status codes are defined in class @link NetUtil and can
     * be overwritten by configuration:
     * <p>
     * Example: You want 503 to be ok instead of error:
     * httpSuccessCodes = [503]
     * <p>
     * During configuration initialization, the value(s) of httpSuccessCodes will be:
     * 1.) Set-added to httpSuccessCodes,
     * 2.) Set-subtracted from the warnings and errors.
     */
    // Make modifiable copies!
    final Set<Integer> httpWarningCodes = new HashSet<>(Web.HTTP_WARNING_CODES);
    final Set<Integer> httpErrorCodes = new HashSet<>(Web.HTTP_ERROR_CODES);
    final Set<Integer> httpSuccessCodes = new HashSet<>(Web.HTTP_SUCCESS_CODES);
    Set<String> prefixOnlyHrefExtensions;
    List<Class<? extends Checker>> checksToExecute;

    public Configuration() {
        this.httpConnectionTimeout = 5000;// 5 secs as default timeout
        this.ignoreIPAddresses = false;// warning if numerical IP addresses
        this.ignoreLocalhost = false;// warning if localhost-URLs
        this.indexFilenames
                = defaultIndexFilenames();
        this.prefixOnlyHrefExtensions = Web.POSSIBLE_EXTENSIONS;
        this.junitOutputStyle = JunitOutputStyle.FLAT;// FLAT for backwards compatibility

        this.checksToExecute = AllCheckers.CHECKER_CLASSES;

        this.httpLinkCacheEnabled = true;// issue #442: cache external link checks
        this.httpLinkCacheTtlMinutes = 7 * 24 * 60;// re-check cached links after a week
    }

    private static Set<String> defaultIndexFilenames() {
        return Arrays.stream("index.html,index.htm".split(",")).collect(Collectors.toSet());
    }

    /**
     * Overrides httpSuccessCodes configuration
     */
    public void overrideHttpSuccessCodes(Set<Integer> additionalSuccessCodes) {
        if (null != additionalSuccessCodes) {
            additionalSuccessCodes.forEach(co -> {
                        httpSuccessCodes.add(co);
                        httpWarningCodes.remove(co);
                        httpErrorCodes.remove(co);
                    }
            );
        } else {
            log.warn("Trying to override http success codes with an empty set of codes");
        }
    }

    /**
     * Overrides httpWarningCodes configuration
     */
    public void overrideHttpWarningCodes(Set<Integer> additionalWarningCodes) {
        if (null != additionalWarningCodes) {
            additionalWarningCodes.forEach(co -> {
                        httpSuccessCodes.remove(co);
                        httpWarningCodes.add(co);
                        httpErrorCodes.remove(co);
                    }
            );
        } else {
            log.warn("Trying to override http warning codes with an empty set of codes");
        }
    }

    /**
     * Overrides httpErrorCodes configuration
     */
    public void overrideHttpErrorCodes(Set<Integer> additionalErrorCodes) {
        if (null != additionalErrorCodes) {
            additionalErrorCodes.forEach(co -> {
                        httpSuccessCodes.remove(co);
                        httpWarningCodes.remove(co);
                        httpErrorCodes.add(co);
                    }
            );
        } else {
            log.warn("Trying to override http error codes with an empty set of codes");
        }
    }

    /**
     * Checks plausibility of configuration:
     * We need at least one HTML file as input, maybe several
     */
    public void validate() throws MisconfigurationException {

        // cannot check if the source directory is null (= unspecified)
        if ((sourceDir == null)) {
            throw new MisconfigurationException("source directory must not be null");
        }

        if ((!sourceDir.exists())) {
            throw new MisconfigurationException("given sourceDir " + sourceDir + " does not exist.");
        }

        // cannot check if both input params are null
        if (sourceDocuments == null) {
            throw new MisconfigurationException("source documents must not be null");
        }

        // empty SrcDocs
        if (sourceDocuments.isEmpty()) {
            throw new MisconfigurationException("source documents must not be empty");
        }

        if (checksToExecute == null || checksToExecute.isEmpty()) {
            throw new MisconfigurationException("checks to execute have to be a non-empty list");
        }
    }

    public boolean isIgnoreLocalhost() {
        return ignoreLocalhost != null && ignoreLocalhost;
    }

    public boolean isIgnoreIPAddresses() {
        return ignoreIPAddresses != null && ignoreIPAddresses;
    }

    public boolean isHttpLinkCacheEnabled() {
        return httpLinkCacheEnabled != null && httpLinkCacheEnabled;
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
