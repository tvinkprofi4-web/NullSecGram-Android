package com.nullsecgram.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.nullsecgram.core.NullSecConfig;
import com.nullsecgram.core.NullSecHistoryStore;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

/**
 * Native settings screen for NullSecGram Ghost Mode, Anti-Delete, Edit History & NullSecAI 1.5.
 */
public class NullSecSettingsActivity extends BaseFragment {

    private interface BoolSetter {
        void set(boolean value);
    }

    @Override
    public View createView(Context context) {
        NullSecConfig.ensureLoaded();

        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("NullSecGram 1.5");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        int bg = Theme.getColor(Theme.key_windowBackgroundGray);
        int cardBg = Theme.getColor(Theme.key_windowBackgroundWhite);
        int textPrimary = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
        int textSecondary = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText);
        int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader);

        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(bg);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, pad, pad, pad * 2);

        addSectionHeader(context, root, "👻 РЕЖИМ ПРИЗРАКА", accent);
        LinearLayout ghostCard = createCard(context, cardBg);
        addSwitchRow(context, ghostCard, "Включить режим призрака",
            "Главный переключатель невидимости во всех чатах",
            NullSecConfig.ghostMode, textPrimary, textSecondary, v -> NullSecConfig.ghostMode = v);
        addSwitchRow(context, ghostCard, "Скрыть чтение сообщений",
            "Не отправлять синие галочки прочтения на сервер",
            NullSecConfig.hideReadMessages, textPrimary, textSecondary, v -> NullSecConfig.hideReadMessages = v);
        addSwitchRow(context, ghostCard, "Скрыть просмотр сторис",
            "Смотреть истории анонимно без отметки просмотра",
            NullSecConfig.hideReadStories, textPrimary, textSecondary, v -> NullSecConfig.hideReadStories = v);
        addSwitchRow(context, ghostCard, "Скрыть статус «В сети»",
            "Принудительно отправлять статус оффлайн",
            NullSecConfig.hideOnlineStatus, textPrimary, textSecondary, v -> NullSecConfig.hideOnlineStatus = v);
        addSwitchRow(context, ghostCard, "Скрыть «печатает / записывает»",
            "Не показывать индикатор набора текста и отправки медиа",
            NullSecConfig.hideTypingStatus, textPrimary, textSecondary, v -> NullSecConfig.hideTypingStatus = v);
        addSwitchRow(context, ghostCard, "Читать чат после отправки",
            "Автоматически отмечать прочитанным при ответе в чат",
            NullSecConfig.markReadAfterSend, textPrimary, textSecondary, v -> NullSecConfig.markReadAfterSend = v);
        root.addView(ghostCard);

        addSectionHeader(context, root, "🛡 АНТИ-УДАЛЕНИЕ И ИСТОРИЯ", accent);
        LinearLayout histCard = createCard(context, cardBg);
        addSwitchRow(context, histCard, "Сохранять удалённые сообщения",
            "Помечать удалённые сообщения значком 🗑 вместо удаления",
            NullSecConfig.saveDeletedMessages, textPrimary, textSecondary, v -> NullSecConfig.saveDeletedMessages = v);
        addSwitchRow(context, histCard, "История редактирования",
            "Сохранять прошлые версии изменённых сообщений (команда .history)",
            NullSecConfig.saveEditHistory, textPrimary, textSecondary, v -> NullSecConfig.saveEditHistory = v);
        addSwitchRow(context, histCard, "Отключить рекламу",
            "Скрывать спонсорские сообщения в каналах и ботах",
            NullSecConfig.disableAds, textPrimary, textSecondary, v -> NullSecConfig.disableAds = v);
        addSwitchRow(context, histCard, "Встроенные команды (.ghost, .ai, .ladder)",
            "Локальный движок команд без Telegram Premium (справка: .nshelp)",
            NullSecConfig.localCommandsEnabled, textPrimary, textSecondary, v -> NullSecConfig.localCommandsEnabled = v);
        root.addView(histCard);

        addSectionHeader(context, root, "⚡️ ВСТРОЕННЫЙ NULLSECAI 1.5", accent);
        LinearLayout aiCard = createCard(context, cardBg);
        TextView keyLabel = new TextView(context);
        keyLabel.setText("API-ключ для локальной команды .ai (хранится только на устройстве):");
        keyLabel.setTextColor(textSecondary);
        keyLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        aiCard.addView(keyLabel);

        EditText keyInput = new EditText(context);
        keyInput.setHint("Вставь API-ключ или используй .setkey в чате");
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        keyInput.setTextColor(textPrimary);
        keyInput.setHintTextColor(textSecondary);
        keyInput.setText(NullSecConfig.aiApiKey == null ? "" : NullSecConfig.aiApiKey);
        aiCard.addView(keyInput);

        Button saveKeyBtn = new Button(context);
        saveKeyBtn.setText("Сохранить API-ключ");
        saveKeyBtn.setOnClickListener(v -> {
            NullSecConfig.aiApiKey = keyInput.getText().toString().trim();
            NullSecConfig.save();
            Toast.makeText(context, "✅ Ключ NullSecAI 1.5 сохранён", Toast.LENGTH_SHORT).show();
        });
        aiCard.addView(saveKeyBtn);
        root.addView(aiCard);

        addSectionHeader(context, root, "🗄 БАЗА ДАННЫХ NULLSECGRAM", accent);
        LinearLayout dbCard = createCard(context, cardBg);
        TextView stats = new TextView(context);
        stats.setText("Сохранено удалённых сообщений: " + NullSecHistoryStore.getDeletedCount()
            + "\nНастройки: nullsec_settings • База: nullsec_history.db");
        stats.setTextColor(textSecondary);
        stats.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        dbCard.addView(stats);

        Button clearBtn = new Button(context);
        clearBtn.setText("Очистить базу удалённых и правок");
        clearBtn.setOnClickListener(v -> {
            NullSecHistoryStore.clearAll();
            stats.setText("Сохранено удалённых сообщений: 0\nНастройки: nullsec_settings • База: nullsec_history.db");
            Toast.makeText(context, "🧹 История NullSecGram очищена", Toast.LENGTH_SHORT).show();
        });
        dbCard.addView(clearBtn);
        root.addView(dbCard);

        TextView footer = new TextView(context);
        footer.setText("NullSecGram 1.5 (Telegram 13.4.6) • Создатель: k3rnel");
        footer.setTextColor(textSecondary);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, AndroidUtilities.dp(18), 0, AndroidUtilities.dp(8));
        root.addView(footer);

        scroll.addView(root, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        fragmentView = scroll;
        return fragmentView;
    }

    private void addSectionHeader(Context ctx, LinearLayout parent, String title, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        tv.setPadding(AndroidUtilities.dp(4), AndroidUtilities.dp(14), 0, AndroidUtilities.dp(6));
        parent.addView(tv);
    }

    private LinearLayout createCard(Context ctx, int bgColor) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(bgColor);
        int p = AndroidUtilities.dp(14);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = AndroidUtilities.dp(8);
        card.setLayoutParams(lp);
        return card;
    }

    private void addSwitchRow(
        Context ctx,
        LinearLayout card,
        String title,
        String subtitle,
        boolean initial,
        int primaryColor,
        int secondaryColor,
        BoolSetter setter
    ) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.rightMargin = AndroidUtilities.dp(12);
        textCol.setLayoutParams(tlp);

        TextView t1 = new TextView(ctx);
        t1.setText(title);
        t1.setTextColor(primaryColor);
        t1.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        textCol.addView(t1);

        TextView t2 = new TextView(ctx);
        t2.setText(subtitle);
        t2.setTextColor(secondaryColor);
        t2.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        textCol.addView(t2);

        Switch sw = new Switch(ctx);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            setter.set(isChecked);
            NullSecConfig.save();
        });

        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        row.addView(textCol);
        row.addView(sw);
        card.addView(row);
    }
}
