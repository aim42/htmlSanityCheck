package org.aim42.htmlsanitycheck

import spock.lang.Specification

// see end-of-file for license information

/**
 * Fast unit-level guard for https://github.com/aim42/htmlSanityCheck/issues/211.
 *
 * The original defect was a static/shared {@code Configuration} registry: values
 * set for one check run bled into another. {@code Configuration} is now an
 * ordinary per-instance POJO (Lombok {@code @Builder}/{@code @Getter}, no static
 * mutable state). This spec asserts that two instances built from the builder
 * keep their own, independent values - so anyone who reintroduces shared or
 * static storage for these fields breaks a cheap, non-parallel test.
 */
class ConfigurationIsolationSpec extends Specification {

    def "two Configuration instances keep their own source settings"() {
        given: "two distinct source setups"
        File dirA = File.createTempDir()
        File dirB = File.createTempDir()
        File fileA = new File(dirA, "a.html")
        File fileB = new File(dirB, "b.html")

        when: "we build two independent configurations"
        Configuration configA = Configuration.builder()
                .sourceDir(dirA)
                .sourceDocuments([fileA] as Set)
                .failOnErrors(true)
                .build()

        Configuration configB = Configuration.builder()
                .sourceDir(dirB)
                .sourceDocuments([fileB] as Set)
                .failOnErrors(false)
                .build()

        then: "each configuration reports exactly its own values"
        configA.sourceDir == dirA
        configA.sourceDocuments == ([fileA] as Set)
        configA.failOnErrors

        configB.sourceDir == dirB
        configB.sourceDocuments == ([fileB] as Set)
        !configB.failOnErrors

        and: "building the second did not mutate the first (no shared state)"
        configA.sourceDir != configB.sourceDir
        configA.sourceDocuments != configB.sourceDocuments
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
