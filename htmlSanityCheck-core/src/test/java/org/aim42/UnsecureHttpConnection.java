package org.aim42;// see end-of-file for license information

import javax.net.ssl.HttpsURLConnection;
import java.net.URL;

public class UnsecureHttpConnection {

    static HttpsURLConnection connection;
//    static String urlstring = "https://google.com";
    static String urlstring = "https://arc42.org";

    public static void main(String[] args) {
        try {
            URL url = new URL(urlstring);
            connection = (HttpsURLConnection) url.openConnection();
            connection.setRequestMethod("HEAD");
            connection.setConnectTimeout(500);
            connection.setRequestProperty("Referer", "https://aim42.org");
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");

            connection.connect();
            int responseCode = connection.getResponseCode();

            System.out.print("ResponseCode for HEAD-request to " + urlstring + " = " + responseCode);

        } catch (Exception e) {
            System.out.println(e.toString());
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
