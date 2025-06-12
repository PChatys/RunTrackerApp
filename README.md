# 🏃‍♂️ Run Track App

Aplikacja mobilna na Androida służąca do śledzenia tras biegowych z wykorzystaniem GPS oraz bazy danych **InfluxDB**. Pozwala rejestrować przebieg trasy, przeglądać historię biegów i wizualizować je na mapie.

## 📱 Funkcje

- Rejestrowanie trasy biegu w czasie rzeczywistym z pomocą GPS.
- Wyświetlanie bieżących statystyk (czas, dystans) w powiadomieniu.
- Zapis trasy (punkty GPS + podsumowanie) do bazy **InfluxDB**.
- Przeglądanie historii zapisanych tras.
- Wyświetlanie trasy na mapie (OpenStreetMap).
- Filtrowanie i wygładzanie danych GPS z wykorzystaniem **filtru Kalmana**.

## 🧱 Technologie

- **Java**, **Android SDK**
- **InfluxDB 2.x** (cloud lub lokalnie)
- **osmdroid** (OpenStreetMap)
- **Live Location Service** + `NotificationManager`
- **Kalman Filter** do wygładzania danych GPS

## 🗺️ Widoki

- `MainActivity` – główny ekran startowy.
- `TrackingActivity` – rejestrowanie trasy biegu.
- `HistoryActivity` – lista zapisanych tras.
- `MapActivity` – wizualizacja trasy na mapie.
- `LocationService` – działający w tle serwis GPS z powiadomieniem.

## 🔐 Ustawienia InfluxDB

W pliku `AppConstraint.java` ustaw dane połączenia:

```java


public class AppConstraint {
    public static final String INFLUXDB_URL = "https://your-influxdb-url";
    public static final String INFLUXDB_TOKEN = "your-token";
    public static final String ORG = "your-org";
    public static final String BUCKET = "your-bucket";
}
```
## 📂 Struktura projektu (moduły)
```
├── AppConstraint.java           // Stałe konfiguracyjne
├── LocationService.java         // Serwis śledzący lokalizację
├── KalmanFilter.java            // Wygładzanie danych
├── MapActivity.java             // Wyświetlanie mapy
├── RouteListAdapter.java        // Adapter listy tras
├── HistoryActivity.java         // Historia biegów
├── TrackingActivity.java        // Rejestracja biegu
```
## Zrzuty ekranu
### Główny Widok Aplikacji 

![Screenshot_20250604_150855_Run_Track_App](https://github.com/user-attachments/assets/999edd31-6b79-4b16-a5f5-90e21314e7d5)

### Historia Aplikacji 
![image](https://github.com/user-attachments/assets/2d0ea98e-a0ea-49f1-9702-16c882c78f5b)

### Powiadomienia 
![Screenshot_20250604_150550_Run_Track_App](https://github.com/user-attachments/assets/db657b49-9bf5-403e-ab9a-55c25fa8d859)

