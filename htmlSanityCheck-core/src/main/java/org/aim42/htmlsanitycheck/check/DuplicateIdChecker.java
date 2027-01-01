package org.aim42.htmlsanitycheck.check;

import lombok.extern.slf4j.Slf4j;
import org.aim42.htmlsanitycheck.Configuration;
import org.aim42.htmlsanitycheck.collect.SingleCheckResults;
import org.aim42.htmlsanitycheck.html.HtmlPage;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
public class DuplicateIdChecker extends Checker {
    private List<String> idStringsList;

    public DuplicateIdChecker(Configuration pConfig) {
        super(pConfig);
    }

    @Override
    protected void initCheckingResultsDescription() {
        getCheckingResults().setWhatIsChecked("Duplicate Definition of id Check");
        getCheckingResults().setSourceItemName("id");
        getCheckingResults().setTargetItemName("duplicate id");
    }

    @Override
    protected SingleCheckResults check(final HtmlPage pageToCheck) {
        Set<String> idStringsSet;
        log.trace("Checking '{}'", pageToCheck.getFile());

        //get list of all tagsWithId '<... id="XYZ"...' in html file

        idStringsList = pageToCheck.getAllIdStrings();
        idStringsSet = new HashSet<>(idStringsList);

        checkForDuplicateIds(idStringsSet);

        return getCheckingResults();

    }

    private void checkForDuplicateIds(Set<String> idStringsSet) {
        idStringsSet.forEach(this::checkForDuplicateDefinition);
    }

    private void checkForDuplicateDefinition(final String idString) {
        getCheckingResults().incNrOfChecks();

        int nrOfOccurrences = (int) idStringsList.stream().filter(it -> it.equals(idString)).count();

        // duplicate, IFF idString appears more than once in idStringsList
        if (nrOfOccurrences > 1) {
            getCheckingResults().newFinding("id \"" + idString + "\" has " + nrOfOccurrences + " definitions.");
        }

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
