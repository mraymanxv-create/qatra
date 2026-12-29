package com.qatra.app;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

// إعداد الطقس: أين أنت؟
public class PlaceActivity extends Activity {
    private TextView state;
    private EditText city;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        int wid = getIntent().getIntExtra("appWidgetId", 0);
        if (wid != 0) setResult(RESULT_OK, new Intent().putExtra("appWidgetId", wid));
        LinearLayout box = Design.page(this, "أين أنت؟", "ليعرض ويدجت الطقس حرارة مدينتك");
        LinearLayout card = Design.card(this, box, 20);
        city = Ui.edit(this, "اكتب اسم مدينتك", false);
        card.addView(city, Ui.lp(this, 4));
        card.addView(Ui.button(this, "حفظ المدينة", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                search(city.getText().toString().trim());
            }
        }), Ui.lp(this, 12));
        card.addView(Ui.button(this, "استعمل موقعي الحالي", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                locate();
            }
        }), Ui.lp(this, 10));
        state = Ui.text(this, "", 16, 0xFFFFFFFF, false);
        box.addView(state, Ui.lp(this, 18));
        box.addView(Ui.button(this, "أضف ويدجت الطقس إلى الشاشة", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppWidgetManager.getInstance(PlaceActivity.this)
                        .requestPinAppWidget(new ComponentName(PlaceActivity.this, Glass.Weather.class), null, null);
            }
        }), Ui.lp(this, 18));
        Design.show(this, box);
        show();
    }

    private void show() {
        final WeatherData w = WeatherData.read(this);
        if (w.place.length() == 0) return;
        boolean got = Store.sp(this).getLong("w_at", 0) > 0;
        state.setText(got ? w.place + "  •  " + w.temp + "°  •  " + w.sky() : w.place + "  •  تعذّر جلب الطقس، تأكد من الإنترنت");
    }

    private void use(String name, double lat, double lon) {
        WeatherData.setPlace(this, name, lat, lon);
        state.setText("جارٍ جلب الطقس…");
        WeatherData.fetch(this, true, new Runnable() {
            @Override
            public void run() {
                show();
            }
        });
    }

    private void search(final String name) {
        if (name.length() == 0) {
            state.setText("اكتب اسم المدينة أولاً");
            return;
        }
        state.setText("أبحث…");
        new Thread() {
            @Override
            public void run() {
                Object[] found = null;
                boolean failed = false;
                try {
                    found = WeatherData.find(name);
                } catch (Throwable t) {
                    failed = true;
                }
                final Object[] r = found;
                final boolean offline = failed;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (r != null) use((String) r[0], (Double) r[1], (Double) r[2]);
                        else state.setText(offline ? "لا يوجد اتصال بالإنترنت" : "لم أجد هذه المدينة، جرّب كتابتها بالفرنسية");
                    }
                });
            }
        }.start();
    }

    private void locate() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 7);
            return;
        }
        final LocationManager lm = getSystemService(LocationManager.class);
        state.setText("أحدد موقعك…");
        try {
            lm.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, getMainExecutor(), new Consumer<Location>() {
                @Override
                public void accept(Location at) {
                    if (at == null) at = lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER);
                    if (at == null) state.setText("تعذّر تحديد الموقع، شغّل «الموقع» أو اكتب المدينة");
                    else named(at.getLatitude(), at.getLongitude());
                }
            });
        } catch (Throwable t) {
            state.setText("تعذّر تحديد الموقع، اكتب اسم المدينة");
        }
    }

    private void named(final double lat, final double lon) {
        new Thread() {
            @Override
            public void run() {
                String name = "موقعي";
                try {
                    List<Address> a = new Geocoder(PlaceActivity.this, new Locale("ar")).getFromLocation(lat, lon, 1);
                    if (a != null && !a.isEmpty() && a.get(0).getLocality() != null) name = a.get(0).getLocality();
                } catch (Throwable ignored) { }
                final String n = name;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        use(n, lat, lon);
                    }
                });
            }
        }.start();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) locate();
        else state.setText("لا بأس، اكتب اسم مدينتك");
    }
}
