package com.example.run_track_app;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import com.influxdb.client.InfluxDBClientOptions;
import com.influxdb.client.QueryApi;
import com.influxdb.client.domain.WritePrecision;
import com.influxdb.client.write.Point;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HistoryActivity extends AppCompatActivity {

    private ListView listView;
    private RouteListAdapter adapter;
    private List<String> routeNames = new ArrayList<>();
    private InfluxDBClient influxDBClient;
    private Map<String, Double> routeDistances = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        Button refreshButton = findViewById(R.id.refreshButton);
        refreshButton.setOnClickListener(v -> refreshRoutes());

        Button homeButton = findViewById(R.id.homeButton);
        homeButton.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(HistoryActivity.this, MainActivity.class);
                startActivity(intent);
            } catch (Exception e) {
                Log.e("HistoryActivity", "Błąd powrotu: " + e.getMessage());
                Toast.makeText(HistoryActivity.this, "Błąd powrotu do ekranu głównego", Toast.LENGTH_SHORT).show();
            }
        });

        listView = findViewById(R.id.routeListView);

        adapter = new RouteListAdapter(this, routeNames, routeDistances, new RouteListAdapter.OnRouteActionListener() {
            @Override
            public void onShowRoute(String routeName) {
                Intent intent = new Intent(HistoryActivity.this, MapActivity.class);
                intent.putExtra("ROUTE_NAME", routeName);
                startActivity(intent);
            }

            @Override
            public void onDeleteRoute(String routeName) {
                showDeleteDialog(routeName);
            }
        });

        listView.setAdapter(adapter);
        refreshRoutes();
    }

    private void refreshRoutes() {
        routeNames.clear();
        adapter.notifyDataSetChanged();
        connectToInfluxDBAndLoadRoutes();
    }

    private void connectToInfluxDBAndLoadRoutes() {
        InfluxDBClientOptions options = InfluxDBClientOptions.builder()
                .url(AppConstraint.INFLUXDB_URL)
                .authenticateToken(AppConstraint.INFLUXDB_TOKEN.toCharArray())
                .org(AppConstraint.ORG)
                .bucket(AppConstraint.BUCKET)
                .build();

        influxDBClient = InfluxDBClientFactory.create(options);
        QueryApi queryApi = influxDBClient.getQueryApi();

        Set<String> deletedRoutes = new HashSet<>();

        String deletedQuery = "from(bucket: \"" + AppConstraint.BUCKET + "\")\n" +
                "  |> range(start: -30d)\n" +
                "  |> filter(fn: (r) => r._measurement == \"deleted_routes\")\n" +
                "  |> filter(fn: (r) => r._field == \"deleted\" and r._value == true)\n" +
                "  |> keep(columns: [\"name\"])";

        queryApi.query(deletedQuery, (cancellableDeleted, deletedRecord) -> {
            String deletedName = deletedRecord.getValueByKey("name").toString();
            deletedRoutes.add(deletedName);
        }, error -> {
            Log.e("InfluxDB", "Błąd zapytania usuniętych: " + error.getMessage());
            runOnUiThread(() -> Toast.makeText(this, "Błąd pobierania usuniętych tras", Toast.LENGTH_SHORT).show());
        }, () -> {
            String flux = "import \"influxdata/influxdb/schema\"\n" +
                    "schema.measurements(bucket: \"" + AppConstraint.BUCKET + "\")";

            queryApi.query(flux, (cancellableAll, record) -> {
                String route = record.getValueByKey("_value").toString();

                if (!route.equals("deleted_routes") && !deletedRoutes.contains(route) && !routeNames.contains(route)) {
                    routeNames.add(route);

                    // Nowe zapytanie o dystans
                    String distanceQuery = "from(bucket: \"" + AppConstraint.BUCKET + "\")\n" +
                            "  |> range(start: -30d)\n" +
                            "  |> filter(fn: (r) => r._measurement == \"" + route + "\")\n" +
                            "  |> filter(fn: (r) => r._field == \"total_distance\")\n" +
                            "  |> filter(fn: (r) => r.type == \"summary\")\n" +
                            "  |> keep(columns: [\"_value\"])";

                    queryApi.query(distanceQuery, (cancellableDistance, distanceRecord) -> {
                        Double distance = ((Number) distanceRecord.getValue()).doubleValue();
                        routeDistances.put(route, distance);

                        runOnUiThread(() -> adapter.notifyDataSetChanged());

                    }, error2 -> {
                        Log.e("InfluxDB", "Błąd pobierania dystansu dla " + route + ": " + error2.getMessage());
                    });
                }

                runOnUiThread(() -> adapter.notifyDataSetChanged());

            }, error -> {
                Log.e("InfluxDB", "Błąd zapytania tras: " + error.getMessage());
                runOnUiThread(() -> Toast.makeText(this, "Błąd pobierania tras", Toast.LENGTH_SHORT).show());
            });
        });
    }

    private void showDeleteDialog(String routeName) {
        new AlertDialog.Builder(this)
                .setTitle("Usuń trasę")
                .setMessage("Czy na pewno chcesz usunąć trasę \"" + routeName + "\"?")
                .setPositiveButton("Usuń", (dialog, which) -> deleteRoute(routeName))
                .setNegativeButton("Anuluj", null)
                .show();
    }

    private void deleteRoute(String routeName) {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            InfluxDBClient client = null;
            try {
                InfluxDBClientOptions options = InfluxDBClientOptions.builder()
                        .url(AppConstraint.INFLUXDB_URL)
                        .authenticateToken(AppConstraint.INFLUXDB_TOKEN.toCharArray())
                        .org(AppConstraint.ORG)
                        .bucket(AppConstraint.BUCKET)
                        .build();

                client = InfluxDBClientFactory.create(options);

                Point point = Point.measurement("deleted_routes")
                        .addTag("name", routeName)
                        .addField("deleted", true)
                        .time(Instant.now(), WritePrecision.NS);

                client.getWriteApi().writePoint(point);

                // Daj InfluxDB chwilę na zapis
                Thread.sleep(500);

                // Odśwież UI po usunięciu
                runOnUiThread(() -> {
                    Toast.makeText(HistoryActivity.this, "🗑️ Oznaczono trasę jako usuniętą: " + routeName, Toast.LENGTH_SHORT).show();
                    refreshRoutes();
                });

            } catch (Exception e) {
                e.printStackTrace();
                showToastOnMainThread("❌ Błąd oznaczania trasy: " + e.getMessage());
            } finally {
                if (client != null) {
                    client.close();
                }
            }
        });
    }

    private void showToastOnMainThread(String message) {
        runOnUiThread(() -> Toast.makeText(HistoryActivity.this, message, Toast.LENGTH_LONG).show());
    }

    @Override
    protected void onDestroy() {
        if (influxDBClient != null) {
            influxDBClient.close();
        }
        super.onDestroy();
    }
}