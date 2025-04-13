package com.example.run_track_app;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.TextView;

import java.util.List;
import java.util.Map;

public class RouteListAdapter extends ArrayAdapter<String> {

    private final Context context;
    private final List<String> routeList;
    private final Map<String, Double> routeDistances;
    private final OnRouteActionListener listener;

    public interface OnRouteActionListener {
        void onShowRoute(String routeName);
        void onDeleteRoute(String routeName);
    }

    public RouteListAdapter(Context context, List<String> routeList, Map<String, Double> routeDistances, OnRouteActionListener listener) {
        super(context, 0, routeList);
        this.context = context;
        this.routeList = routeList;
        this.routeDistances = routeDistances;
        this.listener = listener;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        String routeName = getItem(position);

        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.list_item_route, parent, false);
        }

        TextView routeNameText = convertView.findViewById(R.id.routeNameTextView);
        TextView distanceText = convertView.findViewById(R.id.distanceTextView);
        Button showButton = convertView.findViewById(R.id.showButton);
        Button deleteButton = convertView.findViewById(R.id.deleteButton);

        routeNameText.setText(routeName);
        showButton.setOnClickListener(v -> listener.onShowRoute(routeName));
        deleteButton.setOnClickListener(v -> listener.onDeleteRoute(routeName));

        double distance = routeDistances.containsKey(routeName) ? routeDistances.get(routeName) : 0.0;

        // Przyjazne formatowanie dystansu
        if (distance >= 1000) {
            distanceText.setText(String.format("Dystans: %.2f km", distance / 1000.0));
        } else {
            distanceText.setText(String.format("Dystans: %.2f m", distance));
        }

        return convertView;
    }

}
