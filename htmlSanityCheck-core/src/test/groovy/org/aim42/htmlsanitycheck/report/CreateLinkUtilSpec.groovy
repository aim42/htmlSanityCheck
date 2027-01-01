package org.aim42.htmlsanitycheck.report

import spock.lang.Specification

// see end-of-file for license information

class CreateLinkUtilSpec extends Specification {

    def "inappropriate strings are converted to appropriate link-aware strings"(
            String bad, String good) {

        expect:
            // standard form of convertToLink method replaces whitespace by "X"
            CreateLinkUtil.convertToLink( bad ) == good

        where:
        bad                   | good
        "a.b"                 | "aXb"
        "onefile.html"        | "onefileXhtml"
        "/dir/file.htm"       | "XdirXfileXhtm"
        "file://test.htm"     | "fileXXXtestXhtm"
        "file:///a/b/test.txt"| "fileXXXXaXbXtestXtxt"
        "/a/b@§!.%&"          | "XaXbXXXXXX"
        "Hello World\\Path!"  | "HelloXWorldXPathX"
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
