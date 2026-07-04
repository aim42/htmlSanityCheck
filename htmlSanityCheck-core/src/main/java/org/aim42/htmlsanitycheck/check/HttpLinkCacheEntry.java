package org.aim42.htmlsanitycheck.check;

import lombok.Value;

import java.time.Instant;

@Value
public class HttpLinkCacheEntry {
    int statusCode;
    Instant lastChecked;
}
