package com.example.run_track_app;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import com.influxdb.client.InfluxDBClientOptions;
import com.influxdb.client.QueryApi;
import com.influxdb.query.FluxRecord;

import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

public class MapActivity extends AppCompatActivity {

    private static final String TAG = "MapActivity";
    private MapView map;
    private InfluxDBClient influxDBClient;
    private TextView dataTextView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().setUserAgentValue(getPackageName());
        setContentView(R.layout.activity_map);

        map = findViewById(R.id.mapView);
        map.setMultiTouchControls(true);
        dataTextView = findViewById(R.id.dataTextView);

        Button backButton = findViewById(R.id.backButton);
        backButton.setOnClickListener(v -> {
            Intent intent = new Intent(MapActivity.this, HistoryActivity.class);
            startActivity(intent);
            finish();
        });

        String routeName = getIntent().getStringExtra("ROUTE_NAME");
        Log.d(TAG, "Odebrana nazwa trasy: " + routeName);
        if (routeName == null || routeName.isEmpty()) {
            Toast.makeText(this, "Nie przekazano nazwy trasy", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        fetchAndDrawRoute(routeName);
        fetchRouteSummary(routeName);
    }

    private void fetchAndDrawRoute(String routeName) {
        InfluxDBClientOptions options = InfluxDBClientOptions.builder()
                .url(AppConstraint.INFLUXDB_URL)
                .authenticateToken(AppConstraint.INFLUXDB_TOKEN.toCharArray())
                .org(AppConstraint.ORG)
                .bucket(AppConstraint.BUCKET)
                .build();
        influxDBClient = InfluxDBClientFactory.create(options);
        QueryApi queryApi = influxDBClient.getQueryApi();

        String flux = String.format(
                "from(bucket: \"%s\")\n" +
                        "  |> range(start: -30d)\n" +
                        "  |> filter(fn: (r) => r._measurement == \"%s\")\n" +
                        "  |> filter(fn: (r) => r._field == \"latitude\" or r._field == \"longitude\" or r._field == \"point_index\")\n" +
                        "  |> pivot(rowKey:[\"_time\"], columnKey:[\"_field\"], valueColumn:\"_value\")\n" +
                        "  |> sort(columns:[\"point_index\"], desc: false)",
                AppConstraint.BUCKET, routeName);

        List<GeoPoint> geoPoints = new ArrayList<>();

        queryApi.query(flux,
                (cancellable, record) -> {
                    try {
                        Log.d(TAG, "RECORD: " + record.toString());
                        Double lat = toDouble(record.getValueByKey("latitude"));
                        Double lon = toDouble(record.getValueByKey("longitude"));
                        if (lat != null && lon != null) {
                            geoPoints.add(new GeoPoint(lat, lon));
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Błąd przy parsowaniu punktów: " + e.getMessage());
                    }
                },
                error -> runOnUiThread(() ->
                        Toast.makeText(this, "Błąd pobierania trasy: " + error.getMessage(), Toast.LENGTH_LONG).show()),
                () -> runOnUiThread(() -> {
                    if (geoPoints.isEmpty()) {
                        Toast.makeText(this, "Brak punktów do wyświetlenia", Toast.LENGTH_SHORT).show();
                    } else {
                        drawRouteOnMap(geoPoints);
                    }
                })
        );
    }

    private void drawRouteOnMap(List<GeoPoint> points) {
        Polyline polyline = new Polyline();
        polyline.setPoints(points);
        polyline.setColor(0xFF2196F3);
        polyline.setWidth(8f);

        map.getOverlays().add(polyline);

        Marker startMarker = new Marker(map);
        startMarker.setPosition(points.get(0));
        startMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        startMarker.setTitle("Początek trasy");
        startMarker.setIcon(getResources().getDrawable(android.R.drawable.presence_online, null));

        Marker endMarker = new Marker(map);
        endMarker.setPosition(points.get(points.size() - 1));
        endMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        endMarker.setTitle("Koniec trasy");
        endMarker.setIcon(getResources().getDrawable(android.R.drawable.presence_busy, null));

        map.getOverlays().add(startMarker);
        map.getOverlays().add(endMarker);

        map.getController().setZoom(17.0);
        map.getController().setCenter(points.get(0));
        map.invalidate();
    }

    private void fetchRouteSummary(String routeName) {
        InfluxDBClientOptions options = InfluxDBClientOptions.builder()
                .url(AppConstraint.INFLUXDB_URL)
                .authenticateToken(AppConstraint.INFLUXDB_TOKEN.toCharArray())
                .org(AppConstraint.ORG)
                .bucket(AppConstraint.BUCKET)
                .build();

        influxDBClient = InfluxDBClientFactory.create(options);
        QueryApi queryApi = influxDBClient.getQueryApi();

        String query = String.format(
                "from(bucket: \"%s\")\n" +
                        "  |> range(start: -30d)\n" +
                        "  |> filter(fn: (r) => r._measurement == \"%s\")\n" +
                        "  |> filter(fn: (r) => r.type == \"summary\")\n" +
                        "  |> pivot(rowKey:[\"_time\"], columnKey:[\"_field\"], valueColumn:\"_value\")",
                AppConstraint.BUCKET, routeName);

        final double[] totalDistance = {0};
        final long[] durationMillis = {0};

        queryApi.query(query,
                (cancellable, record) -> {
                    Object distObj = record.getValueByKey("total_distance");
                    Object durObj = record.getValueByKey("duration_millis");

                    if (distObj != null) {
                        totalDistance[0] = toDouble(distObj);
                    }
                    if (durObj != null) {
                        durationMillis[0] = toLong(durObj);
                    }

                    Log.d(TAG, "Pobrano podsumowanie: dystans=" + totalDistance[0] + ", czas=" + durationMillis[0]);
                },
                error -> runOnUiThread(() ->
                        Toast.makeText(this, "Błąd pobierania podsumowania: " + error.getMessage(), Toast.LENGTH_LONG).show()),
                () -> runOnUiThread(() -> {
                    String timeStr = formatDuration(durationMillis[0]);
                    String distanceStr;

                    if (totalDistance[0] >= 1000) {
                        distanceStr = String.format("%.2f km", totalDistance[0] / 1000.0);
                    } else {
                        distanceStr = String.format("%.2f m", totalDistance[0]);
                    }

                    dataTextView.setText("Czas: " + timeStr + " | Dystans: " + distanceStr);
                })
        );
    }

    private String formatDuration(long millis) {
        long seconds = millis / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;

        seconds %= 60;
        minutes %= 60;

        if (hours > 0)
            return String.format("%02dh:%02dm:%02ds", hours, minutes, seconds);
        else
            return String.format("%02dm:%02ds", minutes, seconds);
    }

    private Double toDouble(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        } else if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private long toLong(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        } else if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    @Override
    protected void onDestroy() {
        if (influxDBClient != null) {
            influxDBClient.close();
        }
        super.onDestroy();
    }
}
