package org.aim42.htmlsanitycheck.check

import org.aim42.htmlsanitycheck.Configuration
import org.aim42.htmlsanitycheck.ConfigurationTestHelper
import org.aim42.htmlsanitycheck.collect.SingleCheckResults
import org.aim42.htmlsanitycheck.html.HtmlConst
import org.aim42.htmlsanitycheck.html.HtmlPage
import spock.lang.Rollup
import spock.lang.Specification

class MissingLocalResourcesCheckerSpec extends Specification {
    Checker missingLocalResourcesChecker
    HtmlPage htmlPage
    SingleCheckResults collector

    private Configuration myConfig

    /* executed before every single spec */

    def setup() {
        myConfig = new Configuration()
        missingLocalResourcesChecker = new MissingLocalResourcesChecker(myConfig)

        collector = new SingleCheckResults()
    }

    /**
     * short relative links like "xx/example" are often used as shorthand for
     * "xx/example.html"
     */
    @Rollup
    def "link to existing local file is identified as correct"(linkToLocalFile) {
        given: "link within index.html to local file example.html"

        String HTML = """$HtmlConst.HTML_HEAD $linkToLocalFile $HtmlConst.HTML_END"""

        // 1.) create tmp directory d1
        File d1 = File.createTempDir()

        // 2.) create index.html
        File mainFile = new File(d1, "index.html") << HTML

        // 3.) create local resource file example.html
        File exampleFile = new File(d1, "example.html") << HtmlConst.HTML_HEAD + HtmlConst.HTML_END

        // 4.) configure checker with temp directory
        ConfigurationTestHelper.setSourceConfiguration(myConfig, d1, [exampleFile] as Set)
        missingLocalResourcesChecker = new MissingLocalResourcesChecker(myConfig)

        // 5.)
        htmlPage = new HtmlPage(mainFile)
        when: "checks are performed"
        collector = missingLocalResourcesChecker.performCheck(htmlPage)

        then:
        collector.nrOfProblems() == 0

        where:
        linkToLocalFile << [
                """<a href="example.html">aim42</a>""",
                """<a href="file:///example.html">aim42</a>""",
                """<a href="file:///">aim42</a>"""
        ]

    }

    def "empty page has no errors"() {
        given: "an empty HTML page"
        String HTML = """$HtmlConst.HTML_HEAD $HtmlConst.HTML_END """
        htmlPage = new HtmlPage(HTML)

        when: "page is checked"
        collector = missingLocalResourcesChecker.performCheck(htmlPage)

        then: "no checks are performed"
        collector.nrOfItemsChecked == 0

        and: "no error is found (aka: checkingResult is empty"
        collector.nrOfProblems() == 0
    }

    def "special file is neither directory nor regular file"() {
        given: "a special file (e.g., a pipe or device file) in the temp directory"
        File specialFile
        File tempDir = File.createTempDir()

        if (System.getProperty("os.name").toLowerCase().contains("nix") ||
                System.getProperty("os.name").toLowerCase().contains("inux") ||
                System.getProperty("os.name").toLowerCase().contains("mac")
        ) {
            specialFile = new File(tempDir, "specialFile").with { file ->
                ["mkfifo", file.absolutePath].execute().waitFor()
                return file
            }
        } else {
            specialFile = new File(tempDir, "specialFile")
            specialFile.createNewFile() // Not a true special file on non-Unix systems but used for example
        }

        String linkToSpecialFile = """<a href="${specialFile.name}">Special File</a>"""
        String HTML = """$HtmlConst.HTML_HEAD $linkToSpecialFile $HtmlConst.HTML_END"""

        File mainFile = new File(tempDir, "index.html") << HTML

        ConfigurationTestHelper.setSourceConfiguration(myConfig, tempDir, [specialFile] as Set)
        missingLocalResourcesChecker = new MissingLocalResourcesChecker(myConfig)
        htmlPage = new HtmlPage(mainFile)

        when: "the page with a link to the special file is checked"
        collector = missingLocalResourcesChecker.performCheck(htmlPage)

        then: "one problem should be detected since the checker found one special file"
        collector.nrOfProblems() == 1

        cleanup: "delete temp directory and special file"
        specialFile?.delete()
        tempDir?.deleteDir()
    }

    /**
     * Regression test for issue #342:
     * AsciiDoctor can mangle an auto-generated anchor into an href like
     * "../concepts/workflow.html#<em>catalog</em>". Such an href contains
     * illegal URI characters ("<", ">") and used to make HSC throw an
     * (Invalid)UriSyntaxException and abort the whole run.
     * Since the fix (commits #342 "Handle < and > in URIs as invalid" and
     * #392 "Drop InvalidUriSyntaxException") it must be reported, not thrown:
     *  - MissingLocalResourcesChecker filters it out (not a local resource)
     *  - BrokenCrossReferencesChecker reports it as illegal characters
     * See https://github.com/aim42/htmlSanityCheck/issues/342
     */
    def "#342 emphasis-mangled href is reported, never throws"() {
        given: "a page whose href carries AsciiDoctor-mangled emphasis in the fragment"
        String mangledHref = '''<a href="../concepts/workflow.html#<em>catalog</em>">catalog</a>'''
        String HTML = """$HtmlConst.HTML_HEAD $mangledHref $HtmlConst.HTML_END"""
        htmlPage = new HtmlPage(HTML)

        when: "the missing-local-resources checker runs on that page"
        SingleCheckResults mlrResults = missingLocalResourcesChecker.performCheck(htmlPage)

        then: "it neither throws nor treats the mangled href as a local resource"
        noExceptionThrown()
        mlrResults.nrOfProblems() == 0

        when: "the broken-cross-references checker runs on the same page"
        SingleCheckResults xrefResults =
                new BrokenCrossReferencesChecker(myConfig).performCheck(htmlPage)

        then: "it does not throw but reports the href as containing illegal characters"
        noExceptionThrown()
        xrefResults.nrOfProblems() == 1
        xrefResults.findings.first().toString() ==
                'link "../concepts/workflow.html#<em>catalog</em>" contains illegal characters'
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


