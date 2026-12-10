# 🏃‍♂️ Run Track App (Author: Patryk Chatys)

An Android mobile application for tracking running routes using GPS and an **InfluxDB** database. It allows users to record runs in real time, browse route history, and visualize saved routes on a map.

## 📱 Features

- Real-time running route tracking via GPS.
- Live statistics (time, distance) displayed in a persistent notification.
- Saving routes (GPS coordinates + run summary) to **InfluxDB**.
- Browsing the history of saved runs.
- Route visualization on an interactive map (OpenStreetMap).
- GPS data filtering and smoothing using a **Kalman filter**.

## 🧱 Tech Stack

- **Java**, **Android SDK**
- **InfluxDB 2.x** (Cloud or local instance)
- **osmdroid** (OpenStreetMap)
- **Foreground Location Service** + `NotificationManager`
- **Kalman Filter** for GPS signal smoothing

## 🗺️ App Components & Views

- `MainActivity` – main launch screen.
- `TrackingActivity` – real-time run recording screen.
- `HistoryActivity` – list of saved routes.
- `MapActivity` – route visualization on the map.
- `LocationService` – background GPS tracking service with live notifications.

## 🔐 InfluxDB Configuration

Configure your database credentials in `AppConstraint.java`:

```java
public class AppConstraint {
    public static final String INFLUXDB_URL = "https://your-influxdb-url";
    public static final String INFLUXDB_TOKEN = "your-token";
    public static final String ORG = "your-org";
    public static final String BUCKET = "your-bucket";
}
```

## 📂 Project Structure

```text
├── AppConstraint.java           // Configuration constants
├── LocationService.java         // Background location tracking service
├── KalmanFilter.java            // GPS data smoothing
├── MapActivity.java             // Map visualization
├── RouteListAdapter.java        // RecyclerView/ListView adapter for routes
├── HistoryActivity.java         // Run history screen
├── TrackingActivity.java        // Active run recording screen
```

## 📸 Screenshots

## 📸 Screenshots

<div align="center">
  <table>
    <tr>
      <th align="center">Main View</th>
      <th align="center">Route History</th>
    </tr>
    <tr>
      <td align="center">
        <img src="https://github.com/user-attachments/assets/a09a9638-978b-4ef8-a881-a0cba043f9a3" width="240" alt="Main View" />
      </td>
      <td align="center">
        <img src="https://github.com/user-attachments/assets/2d0ea98e-a0ea-49f1-9702-16c882c78f5b" width="240" alt="Route History" />
      </td>
    </tr>
    <tr>
      <th align="center" colspan="2">Live Notification</th>
    </tr>
    <tr>
      <td align="center" colspan="2">
        <img src="https://github.com/user-attachments/assets/db657b49-9bf5-403e-ab9a-55c25fa8d859" width="420" alt="Notifications" />
      </td>
    </tr>
  </table>
</div>















## Zrzuty ekranu
### Główny Widok Aplikacji 

![image](https://github.com/user-attachments/assets/a09a9638-978b-4ef8-a881-a0cba043f9a3)


### Historia Aplikacji 
![image](https://github.com/user-attachments/assets/2d0ea98e-a0ea-49f1-9702-16c882c78f5b)

### Powiadomienia 
![Screenshot_20250604_150550_Run_Track_App](https://github.com/user-attachments/assets/db657b49-9bf5-403e-ab9a-55c25fa8d859)

