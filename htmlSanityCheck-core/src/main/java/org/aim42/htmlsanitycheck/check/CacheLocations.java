package org.aim42.htmlsanitycheck.check;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.Properties;

public final class CacheLocations {

    private static final String CACHE_FILE_NAME = "http-link-cache.tsv";
    private static final String APP_DIR = "htmlSanityCheck";

    private CacheLocations() {
    }

    public static Path defaultHttpLinkCachePath() {
        return defaultHttpLinkCachePath(System.getenv(), System.getProperties());
    }

    // Visible for testing.
    static Path defaultHttpLinkCachePath(Map<String, String> env, Properties props) {
        String osName = props.getProperty("os.name", "");
        if (osName.startsWith("Windows")) {
            String localAppData = env.get("LOCALAPPDATA");
            if (localAppData != null && !localAppData.isEmpty()) {
                return Paths.get(localAppData, APP_DIR, CACHE_FILE_NAME);
            }
            String userProfile = env.get("USERPROFILE");
            String home = userProfile != null ? userProfile : props.getProperty("user.home", ".");
            return Paths.get(home, ".cache", APP_DIR, CACHE_FILE_NAME);
        }
        String xdg = env.get("XDG_CACHE_HOME");
        String base = (xdg != null && !xdg.isEmpty())
                ? xdg
                : props.getProperty("user.home", ".") + "/.cache";
        return Paths.get(base, APP_DIR, CACHE_FILE_NAME);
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
