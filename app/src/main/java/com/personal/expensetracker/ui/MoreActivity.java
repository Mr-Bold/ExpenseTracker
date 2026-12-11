package com.personal.expensetracker.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;

public final class MoreActivity extends SecureActivity {
    private LinearLayout featureList;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_more);

        featureList = findViewById(R.id.more_feature_list);
        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.more_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());
        requestUnlock(this::showFeatures);
    }

    private void showFeatures() {
        featureList.removeAllViews();
        addFeature(R.string.more_savings, SavingsActivity.class);
        addFeature(R.string.more_reports, ReportsActivity.class);
        addFeature(R.string.more_sms, SmsSettingsActivity.class);
        addFeature(R.string.more_backup, BackupRestoreActivity.class);
        addFeature(R.string.more_settings, SettingsActivity.class);
    }

    private void addFeature(int titleResource, Class<?> destination) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(14));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));
        card.setClickable(true);
        card.setFocusable(true);
        card.setForeground(getDrawable(android.R.drawable.list_selector_background));

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(60));
        cardParams.bottomMargin = dp(14);
        card.setLayoutParams(cardParams);

        LinearLayout content = new LinearLayout(this);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setPadding(dp(18), 0, dp(14), 0);
        card.addView(content);

        TextView title = new TextView(this);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1));
        title.setText(titleResource);
        title.setTextColor(getColor(R.color.ui_242424));
        title.setTextSize(16);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(title);

        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextColor(getColor(R.color.ui_9a6e00));
        arrow.setTextSize(28);
        arrow.setGravity(Gravity.CENTER);
        content.addView(arrow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        card.setContentDescription(getString(titleResource));
        card.setOnClickListener(view -> startActivity(new Intent(this, destination)));
        featureList.addView(card);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
