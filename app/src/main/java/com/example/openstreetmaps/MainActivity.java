package com.example.openstreetmaps;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.preference.PreferenceManager;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.navigationrail.NavigationRailView;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

public class MainActivity extends AppCompatActivity implements LocationListener {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;

    SwipeRefreshLayout swipeRefreshLayout;
    private TextView longitude;
    private TextView latitude;
    private TextView archivalData;
    private TextView bestProviderView;
    private TextView textNetwork;
    private TextView textGps;

    private NavigationRailView railView;
    private MapView map;
    private MapController mapController;
    private Marker locationMarker;
    private LocationManager locationManager;
    private Location location;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.refreshlayout),
                (v, insets) -> {
                    Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                    return insets;
                }
        );

        setSupportActionBar(findViewById(R.id.toolbar));

        swipeRefreshLayout = findViewById(R.id.refreshlayout);
        bestProviderView = findViewById(R.id.bestprovider);

        textNetwork = findViewById(R.id.text_network);
        textGps = findViewById(R.id.text_gps);

        longitude = findViewById(R.id.longitude);
        latitude = findViewById(R.id.latitude);
        archivalData = findViewById(R.id.archival_data);

        railView = findViewById(R.id.navigationRail);

        map = findViewById(R.id.osm);

        initializeMap();

        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        initializeListeners();

        if (hasLocationPermission()) {
            startLocationUpdates();
        } else {
            requestLocationPermission();
        }
        refreshData();
    }

    private void initializeMap() {
        Context context = getApplicationContext();

        Configuration.getInstance().load(context, PreferenceManager.getDefaultSharedPreferences(context));

        XYTileSource cyclOSM = new XYTileSource(
                "CyclOSM",
                0, 20, 256, ".png",
                new String[]{
                        "https://a.tile-cyclosm.openstreetmap.fr/cyclosm/",
                        "https://b.tile-cyclosm.openstreetmap.fr/cyclosm/",
                        "https://c.tile-cyclosm.openstreetmap.fr/cyclosm/"
                },
                "© OpenStreetMap contributors, CyclOSM"
        );

        map.setTileSource(cyclOSM);
        map.setBuiltInZoomControls(true);
        map.setMultiTouchControls(true);

        mapController = (MapController) map.getController();
        mapController.setZoom(12);
    }

    private void refreshData() {
        swipeRefreshLayout.setRefreshing(true);

        if (isNetworkAvailable()) {
            textNetwork.setText("Internet ON");
            textNetwork.setTextColor(Color.GREEN);
        } else {
            textNetwork.setText("Internet OFF");
            textNetwork.setTextColor(Color.RED);
        }

        if (isGpsAvailable()){
            textGps.setText("GPS ON");
            textGps.setTextColor(Color.GREEN);
        }
        else
        {
            textGps.setText("GPS OFF");
            textGps.setTextColor(Color.RED);
        }

        swipeRefreshLayout.setRefreshing(false);
    }

    private void initializeListeners() {

        map.setMapListener(new MapListener() {
            @Override
            public boolean onScroll(ScrollEvent event) {
                Log.i("GPSA", "onScroll()");
                return false;
            }

            @Override
            public boolean onZoom(ZoomEvent event) {
                Log.i("GPSA", "onZoom()");
                return false;
            }
        });

        railView.setOnItemSelectedListener(item ->  itemAction(item.getItemId()));

        swipeRefreshLayout.setOnRefreshListener(this::refreshData);
        swipeRefreshLayout.setColorSchemeColors(Color.YELLOW);
    }

    private boolean hasLocationPermission() {
        return ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
                || ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocationPermission() {
        ActivityCompat.requestPermissions(
                this,
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},
                LOCATION_PERMISSION_REQUEST_CODE
        );
    }
    private void startLocationUpdates() {
        if (!hasLocationPermission()) return;

        try {
            String bestProvider = locationManager.getBestProvider(new Criteria(), true);

            bestProviderView.setText("Best provider: " +(bestProvider != null ? bestProvider : "None"));

            if (ActivityCompat.checkSelfPermission(
                    this, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED) {
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, 1000, 1f, this);
            }

            locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER, 1000, 1f, this);

            if (bestProvider != null) {
                Location lastLocation =
                        locationManager.getLastKnownLocation(bestProvider);

                if (lastLocation != null) {
                    onLocationChanged(lastLocation);
                }
            }

        } catch (SecurityException e) {
            Log.e("GPS", "Location permission error", e);
        }
    }

    private void updateMap(Location location) {
        double latitudeD = location.getLatitude();
        double longitudeD = location.getLongitude();

        latitude.setText(String.format("Latitude: %s", latitudeD));
        longitude.setText(String.format("Longitude: %s", longitudeD));
        archivalData.setText(String.format("%s %s   :   %s\n", archivalData.getText(), latitudeD, longitudeD));
    }

    private void addMarkerToMap(GeoPoint position) {
        if (locationMarker == null) {
            locationMarker = new Marker(map);

            Drawable drawable = getDrawable(R.drawable.ic_baseline_gps_fixed);
            locationMarker.setIcon(drawable);
            locationMarker.setAnchor(
                    Marker.ANCHOR_CENTER,
                    Marker.ANCHOR_BOTTOM
            );
            locationMarker.setTitle("My position");

            map.getOverlays().add(locationMarker);
        }

        locationMarker.setPosition(position);
        map.invalidate();
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager connectivityManager
                = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo activeNetworkInfo = connectivityManager != null ? connectivityManager.getActiveNetworkInfo() : null;
        return activeNetworkInfo != null && activeNetworkInfo.isConnected();
    }

    private boolean isGpsAvailable() {
        LocationManager locationManager =
                (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu, menu);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        itemAction(item.getItemId());
        return super.onOptionsItemSelected(item);
    }

    public boolean itemAction(int id){
        if (id == R.id.send) {
            sendCoordinates();
            return true;
        }

        if (id == R.id.save) {
            saveMap();
            return true;
        }

        if (id == R.id.share) {
            shareResults();
            return true;
        }

        if (id == R.id.weather) {
            Toast.makeText(this, "Weather coming soon!", Toast.LENGTH_SHORT).show();
            return true;
        }
        return false;
    }

    private void sendCoordinates() {
        if (location == null) {
            Toast.makeText(this, "Location unavailable", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"));
        intent.putExtra("sms_body", location.getLatitude() + " " + location.getLongitude());

        startActivity(intent);
    }


    @SuppressLint("ThreadConstraint")
    private void saveMap() {
        Bitmap bitmap = Bitmap.createBitmap(map.getWidth(), map.getHeight(), Bitmap.Config.ARGB_8888);

        map.draw(new Canvas(bitmap));

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "map_" + System.currentTimeMillis() + ".png");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/OpenStreetMaps");

        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);

        if (uri != null) {
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                Toast.makeText(this, "Map image saved!", Toast.LENGTH_SHORT).show();
            } catch (IOException e) {
                Log.e("MainActivity", "Save failed", e);
            }
        }

        bitmap.recycle();
    }

    private void shareResults() {
        if (location == null) {
            Toast.makeText(this, "Location unavailable", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, "My location:\n" + location.getLatitude() + " " +location.getLongitude());

        startActivity(Intent.createChooser(intent, "Share location"));
    }


    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            boolean fineGranted = false;
            boolean coarseGranted = false;

            for (int i = 0; i < permissions.length; i++) {
                if (permissions[i].equals(Manifest.permission.ACCESS_FINE_LOCATION)
                        && grantResults[i] == PackageManager.PERMISSION_GRANTED) {
                    fineGranted = true;
                } else if (permissions[i].equals(Manifest.permission.ACCESS_COARSE_LOCATION)
                        && grantResults[i] == PackageManager.PERMISSION_GRANTED) {
                    coarseGranted = true;
                }
            }

            if (fineGranted) {
                Toast.makeText(this, "FINE location granted", Toast.LENGTH_SHORT).show();
                this.recreate();
            } else if (coarseGranted) {
                Toast.makeText(this, "COARSE location granted", Toast.LENGTH_SHORT).show();
                this.recreate();
            } else {
                Toast.makeText(this, "Location permission denied", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onLocationChanged(@NonNull Location newLocation) {
        location = newLocation;

        updateMap(newLocation);

        GeoPoint position = new GeoPoint(
                newLocation.getLatitude(),
                newLocation.getLongitude()
        );

        addMarkerToMap(position);

        mapController.animateTo(position);
    }
}