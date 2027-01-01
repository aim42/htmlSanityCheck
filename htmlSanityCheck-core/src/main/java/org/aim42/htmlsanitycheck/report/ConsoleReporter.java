package org.aim42.htmlsanitycheck.report;

import org.aim42.htmlsanitycheck.ProductInformation;
import org.aim42.htmlsanitycheck.collect.Finding;
import org.aim42.htmlsanitycheck.collect.PerRunResults;
import org.aim42.htmlsanitycheck.collect.SingleCheckResults;
import org.aim42.htmlsanitycheck.collect.SinglePageResults;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class ConsoleReporter extends Reporter {

    private static final String DOUBLE_DASH_LINE = String.join("", Collections.nCopies(50, "="));
    private static final String DASH_LINE = String.join("", Collections.nCopies(50, "-"));

    /**
     * thin "printing" step: receives each already-rendered line.
     * Rendering (see {@link #render()}) never touches this sink, so the
     * rendered content can be produced and asserted on without side effects.
     */
    protected Consumer<String> printer = System.out::println; // NOSONAR(S106)

    // collects the rendered report lines, so the content can be returned
    private final List<String> renderedLines = new ArrayList<>();

    // from AllChecksRunner - create ConsoleReporter with PerRunResults
    public ConsoleReporter(PerRunResults runResults) {
        super(runResults);
    }

    /**
     * append a single rendered line to the report content.
     * This is the only way the render methods emit output - they have no
     * knowledge of where (or whether) the content is eventually printed.
     */
    private void line(String content) {
        renderedLines.add(content);
    }

    /**
     * Render the complete findings report into a String without any side
     * effect (in particular without printing). This makes the rendering logic
     * unit-testable: the returned value can be asserted on directly.
     *
     * @return the complete rendered report
     */
    public String render() {
        renderedLines.clear();
        // reuse the template method from the superclass; it calls the
        // report* methods below, which only append to renderedLines
        super.reportFindings();
        return String.join(System.lineSeparator(), renderedLines);
    }

    /**
     * Render the report and then print it, line by line, through the
     * configured {@link #printer} sink. Printing is a thin step that is
     * separate from the rendering done in {@link #render()}.
     */
    @Override
    public void reportFindings() {
        render();
        renderedLines.forEach(printer);
    }

    @Override
    public void initReport() {
        Long millis = runResults.checkingTookHowManyMillis();

        line("********* HTML Sanity Check findings report *********");
        line(String.format("created on %s by version %s", createdOnDate, ProductInformation.VERSION));
        line(String.format("checking took %s msecs.", millis));
        line("");
    }

    @Override
    protected void reportOverallSummary() {
        int percentageSuccessful = SummarizerUtil.percentSuccessful(totalNrOfChecks(), totalNrOfFindings());

        String pageStr = (totalNrOfPages() > 1) ? "pages" : "page";
        String issueStr = (totalNrOfFindings() > 1) ? "issues" : "issue";

        line("Summary for all pages:");
        line("======================");
        line(String.format("checked %d items on %d %s,", totalNrOfChecks(), totalNrOfPages(), pageStr));
        line(String.format("found %d %s, %d%% successful.", totalNrOfFindings(), issueStr, percentageSuccessful));
        line(DASH_LINE);
    }

    @Override
    protected void reportPageSummary(SinglePageResults singlePageResults) {
        line(String.format("Summary for file %s%n", singlePageResults.getPageFileName()));
        line(String.format("page path  : %s", singlePageResults.getPageFilePath()));
        line(String.format("page title : %s", singlePageResults.getPageTitle()));
        line(String.format("page size  : %d bytes", singlePageResults.getPageSize()));
    }

    @Override
    protected void reportPageFooter() {
        line(DOUBLE_DASH_LINE);
    }

    @Override
    protected void reportSingleCheckSummary(SingleCheckResults singleCheckResults) {
        line("\n");
        line(DASH_LINE);

        line(String.format("Results for %s", singleCheckResults.getWhatIsChecked()));
        line(String.format("%d %s checked,",
                singleCheckResults.getNrOfItemsChecked(), singleCheckResults.getSourceItemName()));
        line(String.format("%d %s found.",
                singleCheckResults.getNrOfIssues(), singleCheckResults.getTargetItemName()));
        printOptional(singleCheckResults.getGeneralRemark());
    }

    private void printOptional(String optional) {
        if (null != optional && !optional.equals("")) {
            line(optional);
        }
    }

    @Override
    protected void reportSingleCheckDetails(SingleCheckResults singleCheckResults) {
        for (Finding finding : singleCheckResults.getFindings()) {
            line(finding.toString());
        }
        line(DASH_LINE);
    }

    @Override
    protected void closeReport() {
        line("thanx for using HtmlSanityChecker.");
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
