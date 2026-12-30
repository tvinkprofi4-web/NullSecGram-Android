package com.nullsecgram.core;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_stories;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Single MTProto egress filter for NullSecGram Ghost Mode and Anti-Ads.
 */
public final class NullSecGhostHook {
    private static final ConcurrentHashMap<String, Long> readBypassUntil = new ConcurrentHashMap<>();

    private NullSecGhostHook() {
    }

    public static void allowReadBriefly(int account, long dialogId) {
        if (dialogId == 0) {
            return;
        }
        readBypassUntil.put(account + ":" + dialogId, System.currentTimeMillis() + 3500L);
    }

    private static boolean hasReadBypass(int account, long dialogId) {
        Long until = readBypassUntil.get(account + ":" + dialogId);
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() <= until) {
            return true;
        }
        readBypassUntil.remove(account + ":" + dialogId);
        return false;
    }

    private static long extractDialogId(TLRPC.InputPeer peer) {
        if (peer == null) {
            return 0;
        }
        if (peer.user_id != 0) {
            return peer.user_id;
        }
        if (peer.chat_id != 0) {
            return -peer.chat_id;
        }
        if (peer.channel_id != 0) {
            return -peer.channel_id;
        }
        return 0;
    }

    /**
     * Returns true if the outgoing MTProto request must be dropped silently.
     */
    public static boolean interceptRequest(int currentAccount, TLObject object) {
        if (object == null) {
            return false;
        }
        NullSecConfig.ensureLoaded();

        // 1. Disable sponsored channel/bot ads
        if (NullSecConfig.disableAds && object instanceof TLRPC.TL_messages_getSponsoredMessages) {
            return true;
        }

        // 2. Hide online status (force offline = true)
        if (NullSecConfig.isOnlineBlocked() && object instanceof TL_account.updateStatus) {
            ((TL_account.updateStatus) object).offline = true;
            return false;
        }

        // 3. Hide typing / recording / upload activity
        if (NullSecConfig.isTypingBlocked()) {
            if (object instanceof TLRPC.TL_messages_setTyping
                || object instanceof TLRPC.TL_messages_setEncryptedTyping) {
                return true;
            }
        }

        // 4. Hide story views
        if (NullSecConfig.isStoriesBlocked()) {
            if (object instanceof TL_stories.TL_stories_readStories
                || object instanceof TL_stories.TL_stories_incrementStoryViews) {
                return true;
            }
        }

        // 5. Hide message read receipts (unless allowed briefly right after sending a message)
        if (NullSecConfig.isReadBlocked()) {
            if (object instanceof TLRPC.TL_messages_readHistory) {
                long did = extractDialogId(((TLRPC.TL_messages_readHistory) object).peer);
                if (!hasReadBypass(currentAccount, did)) {
                    return true;
                }
            } else if (object instanceof TLRPC.TL_channels_readHistory) {
                TLRPC.TL_channels_readHistory req = (TLRPC.TL_channels_readHistory) object;
                long did = req.channel != null ? -req.channel.channel_id : 0;
                if (!hasReadBypass(currentAccount, did)) {
                    return true;
                }
            } else if (object instanceof TLRPC.TL_messages_readEncryptedHistory
                || object instanceof TLRPC.TL_messages_readMessageContents
                || object instanceof TLRPC.TL_messages_readDiscussion) {
                return true;
            }
        }

        return false;
    }
}
