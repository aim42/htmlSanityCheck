package org.aim42.htmlsanitycheck.collect

import org.junit.Test

import static org.junit.Assert.assertEquals
import static org.junit.Assert.assertTrue

// see end-of-file for license information

class PerRunResultsTest {

    @Test
    public void testEmptyRunResultHasNoPages() {
        PerRunResults runResults = new PerRunResults()

        assertEquals("expect no page checked", 0, runResults.nrOfPagesChecked())
        assertEquals("zero checks expected", 0, runResults.nrOfChecksPerformedOnAllPages())
    }

    // a run with just a single page...
    @Test
    public void testRunWithSinglePage() {
        int nrOfFindings = 3
        int nrOfChecks = 10

        SingleCheckResults scr = new SingleCheckResults()
        (1..nrOfFindings).each { scr.addFinding(new Finding("$it Finding")) }
        (1..nrOfChecks).each { scr.incNrOfChecks() }
        assertEquals("expect $nrOfChecks checks on SingleCheckResults", nrOfChecks,
                scr.nrOfItemsChecked)

        SinglePageResults spr = new SinglePageResults()
        spr.addResultsForSingleCheck(scr)

        PerRunResults runResults = new PerRunResults()
        runResults.addPageResults(spr)

        assertEquals("expect one page", 1, runResults.nrOfPagesChecked())
        assertEquals("expect $nrOfChecks checks on PerRunResults", nrOfChecks,
                runResults.nrOfChecksPerformedOnAllPages())

    }

    @Test
    public void testTimerForRun() {
        int nrOfFindings = 17
        int nrOfChecks = 100
        Long magicNumber = PerRunResults.ILLEGAL_TIMER

        // create instance and start timer
        PerRunResults runResults = new PerRunResults()

        Long actual = runResults.checkingTookHowManyMillis()
        assertEquals("illegal timer should yield magic number", magicNumber, actual)

        SingleCheckResults scr = new SingleCheckResults()
        (1..nrOfFindings).each { scr.addFinding(new Finding("$it Finding")) }
        (1..nrOfChecks).each { scr.incNrOfChecks() }

        SinglePageResults spr = new SinglePageResults()
        spr.addResultsForSingleCheck(scr)
        runResults.addPageResults(spr)

        runResults.stopTimer()

        actual = runResults.checkingTookHowManyMillis()
        assertTrue ("timer should yield positive number", actual > 1)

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
