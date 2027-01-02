package com.penersa.dograma;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

public class PenersaWidgetProvider extends AppWidgetProvider {
    public static final String PREFS_NAME = "penersa_widget_prefs";
    public static final String ACTION_REFRESH = "com.penersa.dograma.WIDGET_REFRESH";
    public static final String EXTRA_WIDGET_ACTION = "widget_action";

    public static void saveSummary(Context context, int orderCount, int pozCount, String totalText, String lastCustomer, String updatedTime) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit()
            .putInt("order_count", Math.max(0, orderCount))
            .putInt("poz_count", Math.max(0, pozCount))
            .putString("total_text", (totalText == null || totalText.trim().isEmpty()) ? "0 ₺" : totalText.trim())
            .putString("last_customer", (lastCustomer == null || lastCustomer.trim().isEmpty()) ? "Henüz kayıt yok" : lastCustomer.trim())
            .putString("updated_time", (updatedTime == null || updatedTime.trim().isEmpty()) ? "Güncel" : updatedTime.trim())
            .apply();
        updateAllWidgets(context);
    }

    public static void updateAllWidgets(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, PenersaWidgetProvider.class));
        if (ids != null && ids.length > 0) {
            for (int id : ids) {
                updateSingleWidget(context, mgr, id);
            }
        }
    }

    private static PendingIntent launchPendingIntent(Context context, int requestCode, String action) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (action != null && !action.isEmpty()) {
            intent.putExtra(EXTRA_WIDGET_ACTION, action);
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    static void updateSingleWidget(Context context, AppWidgetManager mgr, int appWidgetId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int orderCount = prefs.getInt("order_count", 0);
        int pozCount = prefs.getInt("poz_count", 0);
        String totalText = prefs.getString("total_text", "0 ₺");
        String lastCustomer = prefs.getString("last_customer", "Uygulamayı açınca güncellenir");
        String updatedTime = prefs.getString("updated_time", "Hazır");

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_penersa);
        views.setTextViewText(R.id.widgetOrderCount, String.valueOf(orderCount));
        views.setTextViewText(R.id.widgetPozCount, String.valueOf(pozCount));
        views.setTextViewText(R.id.widgetTotalText, totalText);
        views.setTextViewText(R.id.widgetLastCustomer, "Son: " + lastCustomer);
        views.setTextViewText(R.id.widgetUpdated, updatedTime);

        views.setOnClickPendingIntent(R.id.widgetRoot, launchPendingIntent(context, 100, "dashboard"));
        views.setOnClickPendingIntent(R.id.widgetBtnNewOrder, launchPendingIntent(context, 101, "new_order"));
        views.setOnClickPendingIntent(R.id.widgetBtnLastPoz, launchPendingIntent(context, 102, "last_poz"));
        views.setOnClickPendingIntent(R.id.widgetBtnPrices, launchPendingIntent(context, 103, "prices"));
        views.setOnClickPendingIntent(R.id.widgetBtnReport, launchPendingIntent(context, 104, "report"));

        Intent refreshIntent = new Intent(context, PenersaWidgetProvider.class);
        refreshIntent.setAction(ACTION_REFRESH);
        PendingIntent refreshPi = PendingIntent.getBroadcast(
            context,
            105,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        views.setOnClickPendingIntent(R.id.widgetBtnRefresh, refreshPi);

        mgr.updateAppWidget(appWidgetId, views);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_REFRESH.equals(intent.getAction())) {
            updateAllWidgets(context);
        }
    }
}
