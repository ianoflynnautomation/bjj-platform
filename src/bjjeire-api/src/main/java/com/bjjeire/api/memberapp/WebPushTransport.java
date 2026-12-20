package com.bjjeire.api.memberapp;

/** Sends one Web Push. A failure is a signal to use email; it never throws to the caller. */
public interface WebPushTransport {
    /**
     * @param endpoint the browser's push endpoint
     * @param p256dh the subscription's public key
     * @param auth the subscription's auth secret
     * @param payload JSON the service worker shows
     * @return true when the push service accepted it
     */
    boolean send(String endpoint, String p256dh, String auth, String payload);
}
