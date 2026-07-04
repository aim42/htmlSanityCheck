package org.aim42.htmlsanitycheck.check

import spock.lang.Specification

class CacheLocationsSpec extends Specification {

    def "XDG_CACHE_HOME on Linux wins over user.home/.cache"() {
        given:
        def env = [XDG_CACHE_HOME: "/srv/cache"]
        def props = new Properties()
        props.setProperty("os.name", "Linux")
        props.setProperty("user.home", "/home/alice")

        expect:
        CacheLocations.defaultHttpLinkCachePath(env, props).toString() == "/srv/cache/htmlSanityCheck/http-link-cache.tsv"
    }

    def "Linux falls back to user.home/.cache when XDG_CACHE_HOME is unset"() {
        given:
        def env = [:]
        def props = new Properties()
        props.setProperty("os.name", "Linux")
        props.setProperty("user.home", "/home/alice")

        expect:
        CacheLocations.defaultHttpLinkCachePath(env, props).toString() == "/home/alice/.cache/htmlSanityCheck/http-link-cache.tsv"
    }

    def "macOS resolves to user.home/.cache"() {
        given:
        def env = [:]
        def props = new Properties()
        props.setProperty("os.name", "Mac OS X")
        props.setProperty("user.home", "/Users/alice")

        expect:
        CacheLocations.defaultHttpLinkCachePath(env, props).toString() == "/Users/alice/.cache/htmlSanityCheck/http-link-cache.tsv"
    }

    def "Windows prefers LOCALAPPDATA"() {
        given:
        def env = [LOCALAPPDATA: "C:\\Users\\Alice\\AppData\\Local"]
        def props = new Properties()
        props.setProperty("os.name", "Windows 11")
        props.setProperty("user.home", "C:\\Users\\Alice")

        when:
        def path = CacheLocations.defaultHttpLinkCachePath(env, props).toString()

        then:
        path.contains("htmlSanityCheck")
        path.endsWith("http-link-cache.tsv")
        path.startsWith("C:\\Users\\Alice\\AppData\\Local")
    }

    def "Windows falls back to USERPROFILE/.cache when LOCALAPPDATA is unset"() {
        given:
        def env = [USERPROFILE: "C:\\Users\\Alice"]
        def props = new Properties()
        props.setProperty("os.name", "Windows 11")

        when:
        def path = CacheLocations.defaultHttpLinkCachePath(env, props).toString()

        then:
        path.contains(".cache")
        path.contains("htmlSanityCheck")
        path.endsWith("http-link-cache.tsv")
    }
}
