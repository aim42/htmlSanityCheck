package org.aim42.filesystem

import spock.lang.Specification

// see end-of-file for license information
class ImageFileCollectorSpec extends Specification {
    File tempDir

    def setup() {
        tempDir = File.createTempDir()
    }

    // we can identify image files
    def "Is Image File"(String fileName, Boolean isImage) {

        expect:
        FileCollector.isImageFileName(fileName) == isImage

        where:
        fileName     | isImage
        "test.jpg"   | true
        "test.JPG"   | true
        "test.JPEG"  | true
        "TEST.jpeg"  | true
        "test.png"   | true
        "html.PNG"   | true
        "/test.gif"  | true
        "/test.GIF"  | true
        "/a/b/c.pdf" | false
        ".bmp"       | false
        ".svg"       | false
        "a.SVG"      | true
        "a.html"     | false

    }


    // we can identify html files (issue #111: single shared implementation)
    def "Is HTML File"(String fileName, Boolean isHtml) {

        expect:
        FileCollector.isHtmlFileName(fileName) == isHtml

        where:
        fileName        | isHtml
        "index.html"    | true
        "index.htm"     | true
        "/a/b/page.html"| true
        "/a/b/page.htm" | true
        "test.jpg"      | false
        "readme.txt"    | false
        "config.xml"    | false
        "document.pdf"  | false
        "noextension"   | false
        // suffix matching is case-sensitive, as all callers were before dedup
        "INDEX.HTML"    | false
        "page.HTM"      | false
    }

    def "can get HTML files from directory (recursively)"() {
        Set<File> collectedFiles

        setup:
        Set<String> htmlNames = ["root.html", "page.htm"]
        Set<String> otherNames = ["readme.txt", "logo.png", "config.xml"]
        htmlNames.each { new File(tempDir, it) << "<html></html>" }
        otherNames.each { new File(tempDir, it) << "content" }
        File subDir = new File(tempDir, "sub")
        subDir.mkdirs()
        new File(subDir, "nested.html") << "<html></html>"
        new File(subDir, "ignored.md") << "content"

        when:
        collectedFiles = FileCollector.getAllHtmlFilesFromDirectory(tempDir)
        Set<String> collectedFileNames = FileCollector.collectFileNamesFromFiles(collectedFiles)

        then:
        collectedFiles.size() == 3
        collectedFileNames.contains("root.html")
        collectedFileNames.contains("page.htm")
        collectedFileNames.contains("nested.html")
    }

    def "getAllHtmlFilesFromDirectory tolerates null, missing and non-directory input"() {
        expect:
        FileCollector.getAllHtmlFilesFromDirectory(null).isEmpty()
        FileCollector.getAllHtmlFilesFromDirectory(new File(tempDir, "does-not-exist")).isEmpty()

        when:
        File regularFile = new File(tempDir, "plain.html") << "<html></html>"

        then:
        FileCollector.getAllHtmlFilesFromDirectory(regularFile).isEmpty()
    }


    def "can get Images From Directory"() {
        Set<File> collectedFiles
        File file

        Set<String> fnames = ["f1.jpg", "f2.png", "what a funny filename.png", "NOT-SO fuNNy.PNG"]

        when:
        fnames.each {
            new File(tempDir, it) << "some-dummy-content"
        }

        collectedFiles = FileCollector.getAllImageFilesFromDirectory(tempDir)

        Set<String> collectedFileNames = FileCollector.collectFileNamesFromFiles(collectedFiles)

        then:
        // two files found
        collectedFiles.size() == fnames.size()

        fnames.each { fname ->
            assert collectedFileNames.contains( fname )
        }


    }


    def "Collect image files from given directory"(Set<String> files, int imageFileCount) {
        Set<File> collectedFiles
        File f

        when:
        // create defined files under tempDir
        files.each { fileName ->
            f = new File(tempDir, fileName) << "some content"
        }

        collectedFiles = FileCollector.getAllImageFilesFromDirectory(tempDir)

        then:  // find the file we just created
        collectedFiles.size() == imageFileCount


        where:

        files                                | imageFileCount
        ["a.jpg"]                            | 1
        ["a.jpg", "b.png"]                   | 2
        ["a.jpg", "b.txt"]                   | 1
        ["a.jpg", "b.jpg", "c.txt", "d.bmp"] | 3
    }


    def "if we configure just a directory all contained image files are taken"(
            Set dirsAndFiles,
            int imageFileCount) {

        Set<String> emptyFileCollection

        setup:
        emptyFileCollection = new HashSet<String>()


        when:
        DirAndFileCreator.createDirsAndFiles(dirsAndFiles, tempDir)

        // "mock" a configuration
        Set<File> collectedFiles =
                FileCollector.getConfiguredImageFiles(tempDir, emptyFileCollection)

        then:
        collectedFiles.size() == imageFileCount //find the file we just created


        where:
        dirsAndFiles                   | imageFileCount
        [["/a", ["a.jpg"]]]            | 1
        [["/a", ["a1.jpg", "a2.png"]]] | 2

        // nested directories, some files each
        [["/a", ["t1.jpg", "t2.txt", "html.pdf", "h2o.doc"]],
         ["/a/b", ["ab2.jpg", "t3.txt"]],
         ["/a/b/c", ["abc1.png", "t4.txt", "abc2.PNG", "abc3.PNG"]],
         ["/a/b/d", ["abcd1.jpg", "t5.adoc"]],
         ["/a/b/c/d/e", ["abcde1.jpg", "abcde2.jpeg", "abcde3.JPG"]],
         ["/a/b/c/d/f", ["nested.jpg"]]] | 10

    }


}

/*========================================================================
 Copyright 2015 Gernot Starke and aim42 contributors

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


