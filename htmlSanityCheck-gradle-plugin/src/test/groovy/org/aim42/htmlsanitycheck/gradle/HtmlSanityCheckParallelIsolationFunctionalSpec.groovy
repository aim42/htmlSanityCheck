package org.aim42.htmlsanitycheck.gradle

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import spock.lang.Specification

import static org.gradle.testkit.runner.TaskOutcome.FAILED
import static org.gradle.testkit.runner.TaskOutcome.SUCCESS

// see end-of-file for license information

/**
 * Regression test for https://github.com/aim42/htmlSanityCheck/issues/211.
 *
 * The original defect was a static {@code Configuration} registry shared by all
 * plugin tasks in a JVM: when two {@code htmlSanityCheck} tasks ran in parallel,
 * one task's configuration (source directory, failOnErrors, ...) bled into the
 * other. That singleton has since been removed - {@code Configuration} is now a
 * per-task POJO built fresh in {@code HtmlSanityCheckTask.setupConfiguration()}
 * and held in final fields of {@code AllChecksRunner}.
 *
 * This spec guards that isolation: a multi-project build runs two independent
 * {@code htmlSanityCheck} tasks in parallel, each with its own source directory
 * and its own distinctly named HTML file. Assertions are made on the report
 * CONTENT, not only on pass/fail, so that a config-bleed regression (which would
 * cross-reference the wrong project's files, or flip the failOnErrors behaviour)
 * is actually detected.
 */
class HtmlSanityCheckParallelIsolationFunctionalSpec extends Specification {

    static final String VALID_HTML =
            """<!DOCTYPE HTML PUBLIC "-//W3C//DTD HTML 4.01//EN"><html><head></head><body></body><html>"""

    // a unique, detectable defect: a duplicate id (same fixture style as INVALID_HTML elsewhere)
    static final String INVALID_HTML =
            """<html><head></head><body><span id="dup"/><span id="dup"/></body></html>"""

    // distinct file names per project so we can assert report content references only the own file
    static final String PROJ_A_FILE = "valid-a.html"
    static final String PROJ_B_FILE = "duplicate-b.html"

    @Rule
    TemporaryFolder testProjectDir = new TemporaryFolder()

    private void writeProjectFile(String relativePath, String content) {
        File file = new File(testProjectDir.root, relativePath)
        file.parentFile.mkdirs()
        file.text = content
    }

    private void createMultiProjectBuild() {
        // note on paths: the plugin is configured with a relative `file('src')`,
        // which Gradle resolves against each subproject's own directory - so the
        // two tasks necessarily look at different source trees.
        writeProjectFile("settings.gradle", """
            rootProject.name = 'parallel-isolation'
            include 'projA', 'projB'
        """.stripIndent())

        // NOTE: the plugin's DEFAULT checkingResultsDir/junitResultsDir are RELATIVE
        // paths; at execution time they resolve against the JVM working directory
        // (the root project), so in a multi-project build both tasks would write to
        // the same root build/ dir. We therefore set project-relative output dirs via
        // file(...), which Gradle resolves against each subproject dir - giving each
        // task its own, clearly separated report location.

        // projA: only valid HTML, NO failOnErrors -> must succeed
        writeProjectFile("projA/build.gradle", """
            plugins {
                id 'org.aim42.htmlsanitycheck'
            }
            htmlSanityCheck {
                sourceDir = file('src')
                checkingResultsDir = file('build/reports/htmlSanityCheck')
                junitResultsDir = file('build/test-results/htmlSanityCheck')
            }
        """.stripIndent())
        writeProjectFile("projA/src/${PROJ_A_FILE}", VALID_HTML)

        // projB: a file with a unique, detectable defect + failOnErrors -> must fail
        writeProjectFile("projB/build.gradle", """
            plugins {
                id 'org.aim42.htmlsanitycheck'
            }
            htmlSanityCheck {
                sourceDir = file('src')
                checkingResultsDir = file('build/reports/htmlSanityCheck')
                junitResultsDir = file('build/test-results/htmlSanityCheck')
                failOnErrors = true
            }
        """.stripIndent())
        writeProjectFile("projB/src/${PROJ_B_FILE}", INVALID_HTML)
    }

    private GradleRunner parallelRunner(List<String> extraArgs = []) {
        List<String> args = ['htmlSanityCheck', '--parallel', '--max-workers=4', '--continue'] + extraArgs
        GradleRunner.create()
                .withProjectDir(testProjectDir.root)
                .withPluginClasspath()
                .withArguments(args)
    }

    private File reportFor(String project) {
        new File(testProjectDir.root, "${project}/build/reports/htmlSanityCheck/index.html")
    }

    def "parallel htmlSanityCheck tasks stay isolated per project"() {
        given: "a multi-project build with one clean and one defective subproject"
        createMultiProjectBuild()

        when: "both tasks run in parallel"
        BuildResult result = parallelRunner().buildAndFail()

        then: "the build fails specifically on the defective project, not the clean one"
        result.task(":projB:htmlSanityCheck").outcome == FAILED
        result.task(":projA:htmlSanityCheck").outcome == SUCCESS

        and: "each project produced its own report"
        reportFor("projA").exists()
        reportFor("projB").exists()

        when: "we inspect the report content of each project"
        String reportA = reportFor("projA").text
        String reportB = reportFor("projB").text

        then: "projA's report references only its own source file"
        reportA.contains(PROJ_A_FILE)
        !reportA.contains(PROJ_B_FILE)

        and: "projB's report references only its own source file"
        reportB.contains(PROJ_B_FILE)
        !reportB.contains(PROJ_A_FILE)
    }

    def "parallel isolation also holds with the configuration cache enabled"() {
        given: "a multi-project build with one clean and one defective subproject"
        createMultiProjectBuild()

        when: "both tasks run in parallel with the configuration cache"
        BuildResult result = parallelRunner(['--configuration-cache']).buildAndFail()

        then: "isolation still holds: only the defective project fails"
        result.task(":projB:htmlSanityCheck").outcome == FAILED
        result.task(":projA:htmlSanityCheck").outcome == SUCCESS

        and: "report content stays isolated per project"
        reportFor("projA").text.contains(PROJ_A_FILE)
        !reportFor("projA").text.contains(PROJ_B_FILE)
        reportFor("projB").text.contains(PROJ_B_FILE)
        !reportFor("projB").text.contains(PROJ_A_FILE)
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
