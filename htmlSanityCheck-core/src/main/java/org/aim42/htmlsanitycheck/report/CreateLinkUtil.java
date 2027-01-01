package org.aim42.htmlsanitycheck.report;

/**
 * trivial class to convert filenames to html link targets.
 * E.g. the string "/dir/onefile.html" can be converted
 * to "XdirXonefileXhtml" or similar.
 */
public class CreateLinkUtil { // NOSONAR(S1118)
    // \W is regex for all non-word characters
    private static final String NON_WORD_PATTERN = "\\W";

    public static String convertToLink(String stringWithNonWordChars) {
        return stringWithNonWordChars.replaceAll(NON_WORD_PATTERN, "X");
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
