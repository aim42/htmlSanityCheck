package org.aim42.htmlsanitycheck

/**
 * Test-only helper for {@link Configuration}.
 *
 * Holds convenience logic that used to live in the production
 * {@code Configuration} class but is required by tests only
 * (see GitHub issue #194 "move testing-logic into testing classes").
 *
 * The helper resides in the same package as {@link Configuration} so that it
 * can assign the package-private {@code sourceDir} and {@code sourceDocuments}
 * fields directly.
 */
class ConfigurationTestHelper {

    /**
     * Convenience method for simplified testing: sets source directory and
     * source documents on an existing {@link Configuration} instance.
     */
    static void setSourceConfiguration(Configuration config, File sourceDir, Set<File> sourceDocuments) {
        config.@sourceDir = sourceDir
        config.@sourceDocuments = sourceDocuments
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
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 **********************************************************************/
