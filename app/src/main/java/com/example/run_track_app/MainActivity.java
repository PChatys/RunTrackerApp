package com.example.run_track_app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import com.influxdb.client.InfluxDBClientOptions;
import com.influxdb.client.WriteApiBlocking;
import com.influxdb.client.domain.WritePrecision;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private TextView timeTextView, distanceTextView;
    private Button startButton, stopButton, historyButton;
    private TextView runLabel;
    private TextView trackLabel;
    private MapView mapView;
    private boolean tracking = false;
    private long startTime;
    private long stopTime;
    private boolean serviceStarted = false; // Dodaj to jako pole klasy
    private Handler timerHandler = new Handler();
    private Runnable timerRunnable;
    private double totalDistance = 0;
    private Location lastLocation;
    private LocationManager locationManager;
    private android.location.LocationListener locationListener;

    public static final String ACTION_UPDATE_NOTIFICATION = "com.example.run_track_app.UPDATE_NOTIFICATION";
    private List<Location> routePoints = new ArrayList<>();
    private Polyline routeLine;
    private String routeName = "";

    private KalmanFilter kalmanLat = new KalmanFilter();
    private KalmanFilter kalmanLon = new KalmanFilter();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);


        File osmdroidBasePath = new File(getApplicationContext().getFilesDir(), "osmdroid");
        Configuration.getInstance().setOsmdroidBasePath(osmdroidBasePath);
        Configuration.getInstance().setOsmdroidTileCache(new File(osmdroidBasePath, "tile_cache"));
        Configuration.getInstance().setUserAgentValue("com.example.run_track_app");

        startButton = findViewById(R.id.startButton);
        stopButton = findViewById(R.id.stopButton);
        historyButton = findViewById(R.id.historyButton);
        timeTextView = findViewById(R.id.timeTextView);
        distanceTextView = findViewById(R.id.distanceTextView);
        mapView = findViewById(R.id.map);
        runLabel = findViewById(R.id.runLabel);
        trackLabel = findViewById(R.id.trackLabel);
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        routeLine = new Polyline();
        mapView.getOverlayManager().add(routeLine);
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.setBuiltInZoomControls(true);



        MyLocationNewOverlay locationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(this), mapView);
        locationOverlay.enableMyLocation();
        mapView.getOverlays().add(locationOverlay);


        stopButton.setOnClickListener(v -> stopTracking());
        startButton.setOnClickListener(v -> startTracking());


        historyButton.setOnClickListener(v -> {
            if (!tracking) {

                Intent intent = new Intent(MainActivity.this, HistoryActivity.class);
                startActivity(intent);
            }
        });




        stopButton.setVisibility(View.GONE);
        historyButton.setVisibility(View.GONE);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            requestInitialMapCentering();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        }





        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // Android 13+
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        1001);
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    1002);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { // Android 9+
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.FOREGROUND_SERVICE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.FOREGROUND_SERVICE},
                        1003);
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { // Android 10+
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},
                        1004);
            }
        }

    }




    private void updateButtonVisibility() {
        runOnUiThread(() -> {
            if (tracking) {
                startButton.setVisibility(View.GONE);
                stopButton.setVisibility(View.VISIBLE);
                runLabel.setVisibility(View.VISIBLE);
                trackLabel.setVisibility(View.VISIBLE);
            } else {
                startButton.setVisibility(View.VISIBLE);
                stopButton.setVisibility(View.GONE);
                historyButton.setVisibility(View.VISIBLE);
                runLabel.setVisibility(View.GONE);
                trackLabel.setVisibility(View.GONE);
            }
        });
    }

    private void startTracking() {

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Brak uprawnień do lokalizacji!", Toast.LENGTH_SHORT).show();
            return;
        }

        routePoints.clear();
        totalDistance = 0;
        lastLocation = null;
        kalmanLat.reset();
        kalmanLon.reset();

        timeTextView.setText("00:00");
        distanceTextView.setText("0.00 m");
        routeLine.setPoints(new ArrayList<>());
        mapView.invalidate();

        startButton.setText("Rozpoczynanie śledzenia...");
        startButton.setEnabled(false);
        historyButton.setVisibility(View.GONE);
        stopButton.setVisibility(View.GONE);

        // ⏯ STARTUJEMY SERVICE OD RAZU
        Intent serviceIntent = new Intent(MainActivity.this, LocationService.class);
        ContextCompat.startForegroundService(MainActivity.this, serviceIntent);
        serviceStarted = true;

        // 🔁 OPÓŹNIENIE URUCHOMIENIA TIMERA O 500ms
        timerRunnable = new Runnable() {
            @Override
            public void run() {
                if (!tracking) return;
                long millis = System.currentTimeMillis() - startTime;
                int seconds = (int) (millis / 1000);
                int minutes = seconds / 60;
                seconds = seconds % 60;

                String czas = String.format("%02d:%02d", minutes, seconds);
                String dystans = String.format("%.2f m", totalDistance);

                timeTextView.setText(czas);

                // 🛰️ Wysyłka broadcastu
                Log.d("MainActivity", "Wysyłam broadcast: " + czas + ", " + dystans);
                Intent intent = new Intent("com.example.run_track_app.UPDATE_NOTIFICATION");
                intent.putExtra("czas", czas);
                intent.putExtra("dystans", dystans);
                LocalBroadcastManager.getInstance(MainActivity.this).sendBroadcast(intent);


                timerHandler.postDelayed(this, 1000);
            }
        };

        timerHandler.postDelayed(timerRunnable, 500); // ⏱ start po 0.5s
        Toast.makeText(this, "\u23F3 Oczekiwanie na dokładny sygnał GPS...", Toast.LENGTH_SHORT).show();
        startLocationUpdates();
    }

    private void stopTracking() {
        timerHandler.removeCallbacks(timerRunnable);

        if (locationManager != null && locationListener != null) {
            locationManager.removeUpdates(locationListener);
        }

        tracking = false;
        stopTime = System.currentTimeMillis();

        startButton.setText("Start");
        startButton.setEnabled(true);
        updateButtonVisibility();
        showRouteNameDialog();

        Intent serviceIntent = new Intent(this, LocationService.class);
        stopService(serviceIntent);

    }

    private void showRouteNameDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_route_name);

        EditText routeNameEditText = dialog.findViewById(R.id.routeNameEditText);
        Button saveButton = dialog.findViewById(R.id.dialogSaveButton);
        Button cancelButton = dialog.findViewById(R.id.dialogCancelButton);

        saveButton.setOnClickListener(v -> {
            routeName = routeNameEditText.getText().toString().trim();
            if (routeName.isEmpty()) {
                routeName = "Unnamed Route";
                Toast.makeText(MainActivity.this, "Brak nazwy trasy! Używana jest domyślna nazwa.", Toast.LENGTH_SHORT).show();
            }

            boolean influxSuccess = saveDataToInflux();

            if (influxSuccess) {
                Toast.makeText(MainActivity.this, "\u2714 Dane zapisane pomyślnie", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(MainActivity.this, "\u274C Błąd zapisu danych", Toast.LENGTH_LONG).show();
            }

            dialog.dismiss();
        });

        cancelButton.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    @SuppressLint("MissingPermission")
    private void startLocationUpdates() {
        locationListener = location -> {
            if (location.getAccuracy() > 20 || location.getLatitude() == 0.0 || location.getLongitude() == 0.0) {
                Log.w("Location", "Zbyt niedokładna lokalizacja - pominięto: " + location.getAccuracy());
                return;
            }

            double filteredLat = kalmanLat.filter(location.getLatitude());
            double filteredLon = kalmanLon.filter(location.getLongitude());

            Location filteredLocation = new Location(location);
            filteredLocation.setLatitude(filteredLat);
            filteredLocation.setLongitude(filteredLon);

            if (lastLocation != null && lastLocation.distanceTo(filteredLocation) < 1.5f) return;

            routePoints.add(filteredLocation);

            if (!tracking && routePoints.size() >= 2) {
                tracking = true;
                startTime = System.currentTimeMillis();
                timerHandler.post(timerRunnable);
                updateButtonVisibility();
                showToastOnMainThread("\u2705 Rozpoczęto śledzenie");

                GeoPoint startGeo = new GeoPoint(filteredLocation.getLatitude(), filteredLocation.getLongitude());
                runOnUiThread(() -> {
                    mapView.getController().setZoom(17.0);
                    mapView.getController().animateTo(startGeo);
                });
            }

            if (tracking) {
                if (lastLocation != null) {
                    totalDistance += lastLocation.distanceTo(filteredLocation);
                    distanceTextView.setText(String.format("%.2f m", totalDistance));
                }

                lastLocation = filteredLocation;
                List<Location> smoothed = smoothRoute(routePoints);
                routeLine.setPoints(getGeoPointsFromLocations(smoothed));
                mapView.getController().setCenter(new GeoPoint(filteredLat, filteredLon));
                mapView.invalidate();
            }
        };

        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 0, locationListener);
        locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 500, 0, locationListener);
    }

    private boolean saveDataToInflux() {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            InfluxDBClient influxDBClient = null;
            try {
                InfluxDBClientOptions options = InfluxDBClientOptions.builder()
                        .url(AppConstraint.INFLUXDB_URL)
                        .authenticateToken(AppConstraint.INFLUXDB_TOKEN.toCharArray())
                        .org(AppConstraint.ORG)
                        .bucket(AppConstraint.BUCKET)
                        .build();

                influxDBClient = InfluxDBClientFactory.create(options);

                WriteApiBlocking writeApi = influxDBClient.getWriteApiBlocking();

                List<com.influxdb.client.write.Point> points = new ArrayList<>();
                long baseTime = System.currentTimeMillis();

                for (int i = 0; i < routePoints.size(); i++) {
                    Location location = routePoints.get(i);
                    if (location != null) {
                        long timestamp = baseTime + (i * 1000);
                        points.add(com.influxdb.client.write.Point
                                .measurement(routeName)
                                .addTag("name", routeName)
                                .addField("latitude", location.getLatitude())
                                .addField("longitude", location.getLongitude())
                                .addField("accuracy", location.getAccuracy())
                                .addField("point_index", i)
                                .time(timestamp, WritePrecision.MS));
                    }
                }

                long durationMillis = stopTime - startTime;
                points.add(com.influxdb.client.write.Point
                        .measurement(routeName)
                        .addTag("name", routeName)
                        .addTag("type", "summary")
                        .addField("total_distance", totalDistance)
                        .addField("duration_millis", durationMillis)
                        .time(baseTime, WritePrecision.MS));

                writeApi.writePoints(points);

            } catch (Exception e) {
                Log.e("InfluxDB", "Błąd zapisu", e);
            } finally {
                if (influxDBClient != null) influxDBClient.close();
            }
        });
        return true;
    }

    private List<Location> smoothRoute(List<Location> original) {
        List<Location> smoothed = new ArrayList<>();
        int window = 3;
        for (int i = 0; i < original.size(); i++) {
            double sumLat = 0, sumLon = 0;
            int count = 0;
            for (int j = Math.max(0, i - window); j <= Math.min(original.size() - 1, i + window); j++) {
                sumLat += original.get(j).getLatitude();
                sumLon += original.get(j).getLongitude();
                count++;
            }
            Location avg = new Location(original.get(i));
            avg.setLatitude(sumLat / count);
            avg.setLongitude(sumLon / count);
            smoothed.add(avg);
        }
        return smoothed;
    }

    private List<GeoPoint> getGeoPointsFromLocations(List<Location> routePoints) {
        List<GeoPoint> geoPoints = new ArrayList<>();
        for (Location location : routePoints) {
            geoPoints.add(new GeoPoint(location.getLatitude(), location.getLongitude()));
        }
        return geoPoints;
    }

    private void requestInitialMapCentering() {
        android.location.LocationListener initialListener = location -> {
            if (location.getAccuracy() <= 40 && location.getLatitude() != 0.0 && location.getLongitude() != 0.0) {
                GeoPoint geoPoint = new GeoPoint(location.getLatitude(), location.getLongitude());
                runOnUiThread(() -> {
                    mapView.getController().setZoom(17.0);
                    mapView.getController().animateTo(geoPoint);
                });
            }
        };

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {

            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, initialListener);
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000, 0, initialListener);
        } else {
            Log.w("Permissions", "Brak wymaganych uprawnień do lokalizacji (GPS lub NETWORK)");
        }

        new Handler().postDelayed(() -> {
            try {
                locationManager.removeUpdates(initialListener);
            } catch (Exception e) {
                Log.e("MapCenter", "Błąd usuwania nasłuchu", e);
            }
        }, 8000);
    }

    private void showToastOnMainThread(String message) {
        runOnUiThread(() -> Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == 1 && grantResults.length > 1 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED &&
                grantResults[1] == PackageManager.PERMISSION_GRANTED) {
            requestInitialMapCentering();
        } else if (requestCode == 1001) { // POST_NOTIFICATIONS
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("Permissions", "Powiadomienia dozwolone");
            } else {
                Toast.makeText(this, "Brak zgody na powiadomienia", Toast.LENGTH_SHORT).show();
            }
        }
        else if (requestCode == 1003) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("Permissions", "Usługa pierwszoplanowa dozwolona");
            } else {
                Toast.makeText(this, "Brak zgody na usługę w tle", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == 1004) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("Permissions", "Dostęp do lokalizacji w tle dozwolony");
            } else {
                Toast.makeText(this, "Brak zgody na lokalizację w tle", Toast.LENGTH_SHORT).show();
            }
        }
        else {
            Toast.makeText(this, "Uprawnienia lokalizacji są wymagane!", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            requestInitialMapCentering();
        }
        updateButtonVisibility();
    }
}