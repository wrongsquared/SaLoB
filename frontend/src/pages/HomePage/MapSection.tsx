import { useCallback, useEffect } from 'react';
import { MapContainer, TileLayer, useMap, useMapEvents } from 'react-leaflet';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import 'react-leaflet-cluster/dist/assets/MarkerCluster.css';
import 'react-leaflet-cluster/dist/assets/MarkerCluster.Default.css';
import type { Bounds } from '@/shared/api/types';
import type { MapMode } from './useHomeState';
import { EateryModeMarkers, FoodModeMarkers } from './MarkerLayers';

L.Icon.Default.mergeOptions({
  iconRetinaUrl: 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/images/marker-icon-2x.png',
  iconUrl: 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/images/marker-icon.png',
  shadowUrl: 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/images/marker-shadow.png',
});

function boundsFromMap(map: L.Map): Bounds {
  const b = map.getBounds();
  const latSpan = (b.getNorthEast().lat - b.getSouthWest().lat) * 0.5;
  const lngSpan = (b.getNorthEast().lng - b.getSouthWest().lng) * 0.5;
  return {
    minLat: Math.round((b.getSouthWest().lat - latSpan) * 1_000_000) / 1_000_000,
    maxLat: Math.round((b.getNorthEast().lat + latSpan) * 1_000_000) / 1_000_000,
    minLon: Math.round((b.getSouthWest().lng - lngSpan) * 1_000_000) / 1_000_000,
    maxLon: Math.round((b.getNorthEast().lng + lngSpan) * 1_000_000) / 1_000_000,
  };
}

function BoundsTracker({ onBoundsChange }: { onBoundsChange: (bounds: Bounds) => void }) {
  const map = useMap();

  const sync = useCallback(
    (mapInstance: L.Map) => {
      onBoundsChange(boundsFromMap(mapInstance));
    },
    [onBoundsChange],
  );

  useEffect(() => {
    sync(map);
  }, [map, sync]);

  const syncSoon = (mapInstance: L.Map) => {
    setTimeout(() => sync(mapInstance), 0);
  };

  useMapEvents({
    dragend: (e) => syncSoon(e.target),
    zoomend: (e) => syncSoon(e.target),
  });

  return null;
}

interface MapSectionProps {
  mode: MapMode;
  bounds: Bounds | null;
  selectedFoods: string[];
  onBoundsChange: (bounds: Bounds) => void;
  onSelectEatery: (eateryId: string) => void;
}

export default function MapSection({ mode, bounds, selectedFoods, onBoundsChange, onSelectEatery }: MapSectionProps) {
  return (
    <div className="absolute inset-0 isolate">
      <MapContainer
        center={[1.3521, 103.8198]}
        zoom={13}
        className="h-full w-full"
        zoomControl={false}
        keyboard={true}
        scrollWheelZoom={true}
        doubleClickZoom={false}
      >
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
          url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
        />
        <BoundsTracker onBoundsChange={onBoundsChange} />
        {mode === 'eatery' ? (
          <EateryModeMarkers bounds={bounds} onSelect={onSelectEatery} />
        ) : (
          <FoodModeMarkers bounds={bounds} selectedFoods={selectedFoods} />
        )}
      </MapContainer>
    </div>
  );
}
