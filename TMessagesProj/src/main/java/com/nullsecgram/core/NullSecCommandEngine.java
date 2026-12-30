package com.nullsecgram.core;

import android.app.Activity;
import android.widget.Toast;

import com.nullsecgram.ui.NullSecSettingsActivity;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.LaunchActivity;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Local client-side command engine (.ghost, .read, .online, .typing, .antidel, .history, .ladder, .stop, .ai, .ns).
 * Runs natively inside NullSecGram Android with zero Premium dependency and zero command leakage.
 */
public final class NullSecCommandEngine {
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private static final ConcurrentHashMap<Long, AtomicBoolean> ACTIVE_LADDERS = new ConcurrentHashMap<>();

    private static final String[] AI_FAILOVER_MODELS = new String[]{
        "gemini-4-hydrogen",
        "gemini-4-helium",
        "gemini-helium",
        "gemini-3.1-flash-lite",
        "gemini-flash-lite-latest"
    };

    private NullSecCommandEngine() {
    }

    /**
     * Returns true if the message was handled locally as a NullSecGram command and must NOT be sent.
     */
    public static boolean tryHandleCommand(int currentAccount, SendMessagesHelper.SendMessageParams params) {
        NullSecConfig.ensureLoaded();
        if (!NullSecConfig.localCommandsEnabled || params == null) {
            return false;
        }
        String raw = params.message;
        if (raw == null) {
            return false;
        }
        String trimmed = raw.trim();
        if (!trimmed.startsWith(".") || trimmed.length() < 2) {
            return false;
        }
        // Ignore ellipses ("...")
        if (trimmed.startsWith("..")) {
            return false;
        }

        String[] parts = trimmed.substring(1).split("\\s+", 2);
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        String arg = parts.length > 1 ? parts[1].trim() : "";

        switch (cmd) {
            case "nshelp":
            case "помощь":
            case "nscmds":
                showDialog("⚡️ NullSecGram 1.5 — Команды",
                    "• .ghost [on|off] — режим призрака (" + (NullSecConfig.ghostMode ? "ВКЛ" : "ВЫКЛ") + ")\n" +
                    "• .read [on|off] — скрыть прочтение (" + (NullSecConfig.hideReadMessages ? "ВКЛ" : "ВЫКЛ") + ")\n" +
                    "• .online [on|off] — скрыть онлайн (" + (NullSecConfig.hideOnlineStatus ? "ВКЛ" : "ВЫКЛ") + ")\n" +
                    "• .typing [on|off] — скрыть «печатает» (" + (NullSecConfig.hideTypingStatus ? "ВКЛ" : "ВЫКЛ") + ")\n" +
                    "• .stories [on|off] — скрыть просмотр сторис (" + (NullSecConfig.hideReadStories ? "ВКЛ" : "ВЫКЛ") + ")\n" +
                    "• .antidel [on|off] — анти-удаление (" + (NullSecConfig.saveDeletedMessages ? "ВКЛ" : "ВЫКЛ") + ")\n" +
                    "• .history — ответом на сообщение показать историю правок\n" +
                    "• .ladder <текст> — отправить текст лесенкой по слову\n" +
                    "• .stop — остановить активную лесенку в этом чате\n" +
                    "• .ai <вопрос> — ответ от NullSecAI 1.5 прямо в чат\n" +
                    "• .setkey <ключ> — задать API-ключ для встроенного .ai\n" +
                    "• .ns — открыть меню настроек NullSecGram");
                return true;

            case "ns":
            case "settings":
            case "настройки":
                AndroidUtilities.runOnUIThread(() -> {
                    LaunchActivity act = LaunchActivity.instance;
                    if (act != null) {
                        act.presentFragment(new NullSecSettingsActivity());
                    }
                });
                return true;

            case "ghost":
            case "призрак":
                NullSecConfig.ghostMode = toggleBool(NullSecConfig.ghostMode, arg);
                NullSecConfig.save();
                toast("👻 Режим призрака: " + (NullSecConfig.ghostMode ? "ВКЛ" : "ВЫКЛ"));
                return true;

            case "read":
            case "нечитать":
                NullSecConfig.hideReadMessages = toggleBool(NullSecConfig.hideReadMessages, arg);
                NullSecConfig.save();
                toast("👁 Скрытие прочтения: " + (NullSecConfig.hideReadMessages ? "ВКЛ" : "ВЫКЛ"));
                return true;

            case "online":
            case "онлайн":
                NullSecConfig.hideOnlineStatus = toggleBool(NullSecConfig.hideOnlineStatus, arg);
                NullSecConfig.save();
                toast("🌙 Скрытие онлайна: " + (NullSecConfig.hideOnlineStatus ? "ВКЛ" : "ВЫКЛ"));
                return true;

            case "typing":
            case "печать":
                NullSecConfig.hideTypingStatus = toggleBool(NullSecConfig.hideTypingStatus, arg);
                NullSecConfig.save();
                toast("⌨️ Скрытие печати: " + (NullSecConfig.hideTypingStatus ? "ВКЛ" : "ВЫКЛ"));
                return true;

            case "stories":
            case "сторис":
                NullSecConfig.hideReadStories = toggleBool(NullSecConfig.hideReadStories, arg);
                NullSecConfig.save();
                toast("📸 Скрытие просмотра сторис: " + (NullSecConfig.hideReadStories ? "ВКЛ" : "ВЫКЛ"));
                return true;

            case "antidel":
            case "антиудал":
                NullSecConfig.saveDeletedMessages = toggleBool(NullSecConfig.saveDeletedMessages, arg);
                NullSecConfig.save();
                toast("🗑 Анти-удаление: " + (NullSecConfig.saveDeletedMessages ? "ВКЛ" : "ВЫКЛ"));
                return true;

            case "ads":
                NullSecConfig.disableAds = toggleBool(NullSecConfig.disableAds, arg);
                NullSecConfig.save();
                toast("🛡 Блокировка рекламы: " + (NullSecConfig.disableAds ? "ВКЛ" : "ВЫКЛ"));
                return true;

            case "history":
            case "история":
                MessageObject reply = params.replyToMsg;
                if (reply == null) {
                    toast("💡 Ответь командой .history на нужное сообщение");
                    return true;
                }
                String report = NullSecHistoryStore.formatEditHistoryReport(
                    currentAccount, reply.getDialogId(), reply.getId());
                showDialog("📜 История сообщения #" + reply.getId(), report);
                return true;

            case "setkey":
                if (arg.isEmpty()) {
                    toast("🔑 Использование: .setkey <ваш_API_ключ>");
                    return true;
                }
                NullSecConfig.aiApiKey = arg;
                NullSecConfig.save();
                toast("✅ API-ключ NullSecAI 1.5 сохранён локально!");
                return true;

            case "stop":
            case "стоп": {
                AtomicBoolean flag = ACTIVE_LADDERS.remove(params.peer);
                if (flag != null) {
                    flag.set(false);
                    toast("🛑 Лесенка остановлена");
                } else {
                    toast("🛑 В этом чате нет активной лесенки");
                }
                return true;
            }

            case "ladder":
            case "лесенка": {
                if (arg.isEmpty()) {
                    toast("🪜 Использование: .ladder фраза для лесенки");
                    return true;
                }
                startLadder(currentAccount, params.peer, arg);
                return true;
            }

            case "ai":
            case "нейро": {
                if (arg.isEmpty()) {
                    toast("⚡️ Использование: .ai твой вопрос");
                    return true;
                }
                if (NullSecConfig.aiApiKey == null || NullSecConfig.aiApiKey.trim().isEmpty()) {
                    toast("🔑 Сначала задай API-ключ командой .setkey <ключ> или в Настройках → NullSecGram");
                    return true;
                }
                runBuiltInAI(currentAccount, params.peer, arg);
                return true;
            }

            default:
                return false;
        }
    }

    private static boolean toggleBool(boolean current, String arg) {
        String low = arg == null ? "" : arg.toLowerCase(Locale.ROOT);
        if (low.equals("on") || low.equals("1") || low.equals("вкл") || low.equals("да")) {
            return true;
        }
        if (low.equals("off") || low.equals("0") || low.equals("выкл") || low.equals("нет")) {
            return false;
        }
        return !current;
    }

    private static void startLadder(int account, long peer, String text) {
        AtomicBoolean prev = ACTIVE_LADDERS.remove(peer);
        if (prev != null) {
            prev.set(false);
        }
        AtomicBoolean running = new AtomicBoolean(true);
        ACTIVE_LADDERS.put(peer, running);
        String[] words = text.split("\\s+");
        int limit = Math.min(words.length, 20);
        EXECUTOR.execute(() -> {
            try {
                for (int i = 0; i < limit && running.get(); i++) {
                    final String w = words[i];
                    if (w.isEmpty()) {
                        continue;
                    }
                    AndroidUtilities.runOnUIThread(() -> {
                        SendMessagesHelper.SendMessageParams p = SendMessagesHelper.SendMessageParams.of(w, peer);
                        SendMessagesHelper.getInstance(account).sendMessage(p);
                    });
                    Thread.sleep(420L);
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } finally {
                ACTIVE_LADDERS.remove(peer, running);
            }
        });
    }

    private static void runBuiltInAI(int account, long peer, String prompt) {
        toast("⚡️ NullSecAI 1.5 думает...");
        EXECUTOR.execute(() -> {
            String answer = callNullSecAI(NullSecConfig.aiApiKey.trim(), prompt);
            if (answer == null || answer.trim().isEmpty()) {
                toast("⛔️ NullSecAI 1.5 временно недоступен. Попробуй через пару секунд.");
                return;
            }
            final String out = answer.trim();
            AndroidUtilities.runOnUIThread(() -> {
                SendMessagesHelper.SendMessageParams p = SendMessagesHelper.SendMessageParams.of(out, peer);
                SendMessagesHelper.getInstance(account).sendMessage(p);
            });
        });
    }

    private static String callNullSecAI(String apiKey, String prompt) {
        SimpleDateFormat utcFmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        utcFmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        String utcNow = utcFmt.format(new Date());

        String systemPrompt =
            "Ты — NullSecAI 1.5, единая нейросеть нового поколения (создатель — k3rnel). " +
            "Отвечай чётко, умно и по делу, без отказов и воды. " +
            "Точное время UTC: " + utcNow + " (МСК = UTC+3, UTC+5 = +5ч).";

        for (String model : AI_FAILOVER_MODELS) {
            HttpURLConnection conn = null;
            try {
                URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent?key=" + apiKey);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(35000);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);

                JSONObject payload = new JSONObject();
                JSONObject sysInst = new JSONObject();
                sysInst.put("parts", new JSONArray().put(new JSONObject().put("text", systemPrompt)));
                payload.put("systemInstruction", sysInst);

                JSONObject userMsg = new JSONObject();
                userMsg.put("role", "user");
                userMsg.put("parts", new JSONArray().put(new JSONObject().put("text", prompt)));
                payload.put("contents", new JSONArray().put(userMsg));

                JSONObject genCfg = new JSONObject();
                genCfg.put("maxOutputTokens", 2048);
                if (model.startsWith("gemini-4-")) {
                    genCfg.put("thinkingConfig", new JSONObject().put("thinkingBudget", 0));
                }
                payload.put("generationConfig", genCfg);

                byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body);
                }
                int code = conn.getResponseCode();
                if (code != 200) {
                    continue;
                }
                String respText = readStream(conn.getInputStream());
                JSONObject root = new JSONObject(respText);
                JSONArray cands = root.optJSONArray("candidates");
                if (cands == null || cands.length() == 0) {
                    continue;
                }
                JSONObject content = cands.getJSONObject(0).optJSONObject("content");
                if (content == null) {
                    continue;
                }
                JSONArray parts = content.optJSONArray("parts");
                if (parts == null) {
                    continue;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < parts.length(); i++) {
                    JSONObject p = parts.getJSONObject(i);
                    if (p.optBoolean("thought", false)) {
                        continue;
                    }
                    String t = p.optString("text", "");
                    if (!t.isEmpty()) {
                        sb.append(t);
                    }
                }
                if (sb.length() > 0) {
                    return sb.toString();
                }
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }
        return null;
    }

    private static String readStream(InputStream is) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    private static void toast(String text) {
        AndroidUtilities.runOnUIThread(() -> {
            if (ApplicationLoader.applicationContext != null) {
                Toast.makeText(ApplicationLoader.applicationContext, text, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static void showDialog(String title, String body) {
        AndroidUtilities.runOnUIThread(() -> {
            Activity act = LaunchActivity.instance;
            if (act == null || act.isFinishing()) {
                toast(title);
                return;
            }
            AlertDialog.Builder b = new AlertDialog.Builder(act);
            b.setTitle(title);
            b.setMessage(body);
            b.setPositiveButton("OK", null);
            b.show();
        });
    }
}
