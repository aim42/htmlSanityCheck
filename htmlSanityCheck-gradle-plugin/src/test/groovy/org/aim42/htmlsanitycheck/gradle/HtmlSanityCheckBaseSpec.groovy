package org.aim42.htmlsanitycheck.gradle

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import spock.lang.Specification

class HtmlSanityCheckBaseSpec extends Specification {
    final static VALID_HTML = """<!DOCTYPE HTML PUBLIC "-//W3C//DTD HTML 4.01//EN"><html><head></head><body></body><html>"""
    final static INVALID_HTML = """<body><span id="id"/><span id="id"/></body> """

    @Rule
    TemporaryFolder testProjectDir = new TemporaryFolder()
    File sourceDir
    File buildDir
    File buildFile
    File htmlFile

    def setup() {
        buildDir = testProjectDir.newFolder("build")
        sourceDir = testProjectDir.newFolder("src")
        sourceDir.mkdirs()
        htmlFile = new File (sourceDir, "test.html")
    }

    protected void createBuildFile(String extendedTaskConfig = "") {
        // a note on writing paths to the build script on windows:
        // - the default file separator is a backslash
        // - as the path is written into a quoted string, backslashes should be quoted
        // - to avoid string manipulation or similar, we use URIs to avoid the problem
        //   (URIs consist of / instead of backslashes)
        buildFile = testProjectDir.newFile('build.gradle') << """
            plugins {
                id 'org.aim42.htmlsanitycheck'
            }

            htmlSanityCheck {
                sourceDir = file ("src")
                checkingResultsDir = file ("build")

                ${extendedTaskConfig}
            }
        """.stripIndent()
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
