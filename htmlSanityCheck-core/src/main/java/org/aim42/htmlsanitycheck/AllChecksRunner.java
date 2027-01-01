package org.aim42.htmlsanitycheck;

import org.aim42.htmlsanitycheck.check.Checker;
import org.aim42.htmlsanitycheck.check.CheckerCreator;
import org.aim42.htmlsanitycheck.collect.PerRunResults;
import org.aim42.htmlsanitycheck.collect.SingleCheckResults;
import org.aim42.htmlsanitycheck.collect.SinglePageResults;
import org.aim42.htmlsanitycheck.html.HtmlPage;
import org.aim42.htmlsanitycheck.report.ConsoleReporter;
import org.aim42.htmlsanitycheck.report.HtmlReporter;
import org.aim42.htmlsanitycheck.report.JUnitXmlReporter;
import org.aim42.htmlsanitycheck.report.LoggerReporter;
import org.aim42.htmlsanitycheck.report.Reporter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Coordinates and runs all available html sanity checks.  Convenience class,
 * delegates (most) work to a @see ChecksRunner
 * <p>
 * <ol>
 *     <li>parse the html file </li>
 *     <li>initialize and run image file checker </li>
 *     <li></li>
 *     <li></li>
 * </ol>
 * <p>
 * Uses @see Checker instances (they implement the
 * <a href="http://en.wikipedia.org/wiki/Template_method_pattern">
 * template pattern</a>)
 **/

public class AllChecksRunner {

    // we check a collection of files:
    private final Set<File> filesToCheck;

    // where do we put our results?
    private final File checkingResultsDir;

    // where do we put our junit results?
    private final File junitResultsDir;

    // checker instances
    private final List<Checker> checkers;

    // keep all results
    private final PerRunResults resultsForAllPages;

    // configuration (needed for junit output style)
    private final Configuration configuration;

    private static final Logger logger = LoggerFactory.getLogger(AllChecksRunner.class);

    /**
     * runs all available checks
     */

    public AllChecksRunner(Configuration configuration) {
        super();

        this.configuration = configuration;
        this.filesToCheck = configuration.getSourceDocuments();

        // TODO: #185 (checker classes shall be detected automatically (aka CheckerFactory)
        // CheckerFactory needs the configuration
        List<Class<? extends Checker>> checkerClasses = configuration.getChecksToExecute();
        this.checkers = CheckerCreator.createCheckerClassesFrom(checkerClasses, configuration);

        this.resultsForAllPages = new PerRunResults();

        this.checkingResultsDir = configuration.getCheckingResultsDir();
        this.junitResultsDir = configuration.getJunitResultsDir();

        logger.debug("AllChecksRunner created with {} checkers for {} files",
                this.checkers.size(), filesToCheck.size());
    }

    /**
     * Performs all available checks on pageToCheck
     */
    public PerRunResults performAllChecks() throws IOException {
        return performAllChecks(true);
    }

    public PerRunResults performAllChecks(boolean useConsoleReporter) throws IOException {
        logger.debug("entered performAllChecks ({})", useConsoleReporter);

        for (File file : filesToCheck) {
            resultsForAllPages.addPageResults(
                    performChecksForOneFile(file));
        }

        // give every checker a chance to finalize run-scoped state,
        // e.g. persist the http link cache (issue #442)
        for (Checker checker : checkers) {
            checker.finishRun();
        }

        // after all checks, stop the timer...
        resultsForAllPages.stopTimer();

        // and then report the results
        reportCheckingResultsOnLogger();
        /* Determines if the report is output to the console. */
        if (useConsoleReporter) {
            reportCheckingResultsOnConsole();
        }
        if (checkingResultsDir != null) {
            reportCheckingResultsAsHTML(checkingResultsDir.getAbsolutePath());
        }
        if (junitResultsDir != null) {
            reportCheckingResultsAsJUnitXml(junitResultsDir.getAbsolutePath());
        }

        return resultsForAllPages;

    }

    /**
     * Performs all configured checks on a single HTML file.
     * <p>
     * Creates a {@link org.aim42.htmlsanitycheck.collect.SinglePageResults} instance to keep checking results.
     */
    private SinglePageResults performChecksForOneFile(File thisFile) throws IOException {

        // the currently processed (parsed) HTML page
        HtmlPage pageToCheck = HtmlPage.parseHtml(thisFile);

        // initialize results for this page
        SinglePageResults collectedResults =
                new SinglePageResults(
                        thisFile.getName(),
                        thisFile.getCanonicalPath(),
                        pageToCheck.getDocumentTitle(),
                        pageToCheck.getDocumentSize(),
                        new ArrayList<>()
                );

        // apply every checker to this page
        // ToDo: parallelize with GPARS?

        for (Checker checker : checkers) {
            SingleCheckResults singleCheckResults = checker.performCheck(pageToCheck);
            collectedResults.addResultsForSingleCheck(singleCheckResults);
        }

        return collectedResults;
    }

    /**
     * reports results on stdout
     * TODO:
     */
    private void reportCheckingResultsOnConsole() {
        Reporter reporter = new ConsoleReporter(resultsForAllPages);

        reporter.reportFindings();
    }

    /**
     * reports results to logger
     * TODO: report results to logger
     */
    private void reportCheckingResultsOnLogger() {
        Reporter reporter = new LoggerReporter(resultsForAllPages, logger);
        reporter.reportFindings();
    }

    /**
     * Report results in HTML file(s)
     */
    private void reportCheckingResultsAsHTML(String resultsDir) {
        Reporter reporter = new HtmlReporter(resultsForAllPages, resultsDir);
        reporter.reportFindings();
    }

    /**
     * Report results in JUnit XML
     */
    private void reportCheckingResultsAsJUnitXml(String resultsDir) {
        Reporter reporter = new JUnitXmlReporter(resultsForAllPages, resultsDir,
                configuration.getJunitOutputStyle());
        reporter.reportFindings();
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
