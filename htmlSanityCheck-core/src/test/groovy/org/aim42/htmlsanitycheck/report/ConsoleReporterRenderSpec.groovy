package org.aim42.htmlsanitycheck.report

import org.aim42.htmlsanitycheck.collect.Finding
import org.aim42.htmlsanitycheck.collect.PerRunResults
import org.aim42.htmlsanitycheck.collect.SingleCheckResults
import org.aim42.htmlsanitycheck.collect.SinglePageResults
import spock.lang.Specification

// see end-of-file for license information

/**
 * Proves the refactoring for issue #114: the ConsoleReporter renders its
 * findings into a returnable String via {@link ConsoleReporter#render()},
 * so the rendering logic can be asserted on directly - without redirecting
 * System.out. The actual printing is a separate, thin step.
 */
class ConsoleReporterRenderSpec extends Specification {

    private PerRunResults runResults
    private ConsoleReporter reporter

    def setup() {
        SingleCheckResults checkResults = new SingleCheckResults()
        checkResults.setWhatIsChecked("Missing Images Check")
        checkResults.setSourceItemName("image")
        checkResults.setTargetItemName("missing image")
        checkResults.incNrOfChecks()
        checkResults.addFinding(new Finding("image 'logo.png' missing"))

        SinglePageResults pageResults = new SinglePageResults(
                "index.html", "/tmp/index.html", "Index", 4711, new ArrayList<>())
        pageResults.addResultsForSingleCheck(checkResults)

        runResults = new PerRunResults()
        runResults.addPageResults(pageResults)

        reporter = new ConsoleReporter(runResults)
    }

    def "render() returns the complete report as a String"() {
        when: "the report is rendered (no printing, just a return value)"
        String report = reporter.render()

        then: "the returned content carries every section of the report"
        report.contains("HTML Sanity Check findings report")
        report.contains("Summary for all pages:")
        report.contains("Summary for file index.html")
        report.contains("page title : Index")
        report.contains("page size  : 4711 bytes")
        report.contains("Results for Missing Images Check")
        report.contains("1 image checked,")
        report.contains("1 missing image found.")
        report.contains("image 'logo.png' missing")
        report.contains("thanx for using HtmlSanityChecker.")
    }

    def "printing is a thin step that emits exactly the rendered content"() {
        given: "a collecting printer replaces the System.out sink"
        List<String> printed = []
        reporter.printer = { String s -> printed.add(s) }

        when: "findings are reported"
        reporter.reportFindings()

        then: "the printed lines join to exactly the rendered report"
        String.join(System.lineSeparator(), printed) == reporter.render()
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
