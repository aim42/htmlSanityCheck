package org.aim42.htmlsanitycheck.gradle

import org.aim42.htmlsanitycheck.MisconfigurationException
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder

class HtmlSanityCheckTaskSpec extends HtmlSanityCheckBaseSpec {
    Project project
    HtmlSanityCheckTask task

    def setup () {
        project = ProjectBuilder.builder().withProjectDir(testProjectDir.root).build()
        task = project.tasks.register(HtmlSanityCheckPlugin.HTML_SANITY_CHECK, HtmlSanityCheckTask).get()
    }

    def "should initialize task with defaults"() {
        expect:
        task.failOnErrors == false
        task.httpConnectionTimeout == 5000
        task.ignoreLocalHost == false
        task.ignoreIPAddresses == false
        task.checkingResultsDir == new File(project.DEFAULT_BUILD_DIR_NAME, '/reports/htmlSanityCheck/')
        task.junitResultsDir == new File(project.DEFAULT_BUILD_DIR_NAME, '/test-results/htmlSanityCheck/')
    }

    def "should work with simple file"() {
        given:
        htmlFile << VALID_HTML
        task.setSourceDir(testProjectDir.root)
        task.httpSuccessCodes = [299]
        task.httpErrorCodes = [599]
        task.httpWarningCodes = [199]

        when:
        task.sanityCheckHtml()

        then:
        task.sourceDocuments != null
    }

    def "should throw exception if configuration is invalid"() {
        when:
        task.sanityCheckHtml()

        then:
        def e = thrown(MisconfigurationException)
        e.message.contains("source directory must not be null")
    }

    def "should fail on invalid HTML with failOnErrors"() {
        given:
        htmlFile << INVALID_HTML
        task.failOnErrors = true
        task.setSourceDir(testProjectDir.root)

        when:
        task.sanityCheckHtml()

        then:
        def e = thrown(GradleException)
        e.message.contains("Your build configuration included 'failOnErrors=true', and 1 error(s) were found on all checked pages.")
    }

    def "should include .htm files when auto-populating sourceDocuments"() {
        given:
        // Create .htm file
        def htmFile = new File(sourceDir, "document.htm")
        htmFile << VALID_HTML

        // Create .html file
        htmlFile << VALID_HTML

        // Create subdirectory with .htm file
        def subDir = new File(sourceDir, "docs")
        subDir.mkdirs()
        def nestedHtmFile = new File(subDir, "nested.htm")
        nestedHtmFile << VALID_HTML

        when:
        task.setSourceDir(testProjectDir.root)

        then:
        task.sourceDocuments != null
        // Verify that sourceDocuments includes both .html and .htm files
        def fileNames = task.sourceDocuments.files.collect { it.name }
        fileNames.contains("test.html")
        fileNames.contains("document.htm")
        fileNames.contains("nested.htm")
        task.sourceDocuments.files.size() == 3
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
