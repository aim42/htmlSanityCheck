package org.aim42.htmlsanitycheck.comparator;

import net.ricecode.similarity.SimilarityScore;

import java.math.BigDecimal;
import java.util.Comparator;

public class SimilarityScoreComparator implements Comparator <SimilarityScore> {
    @Override
    public int compare(SimilarityScore o1, SimilarityScore o2) {
        BigDecimal score1 = BigDecimal.valueOf(o1.getScore());
        BigDecimal score2 = BigDecimal.valueOf(o2.getScore());
        return score2.compareTo(score1);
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
