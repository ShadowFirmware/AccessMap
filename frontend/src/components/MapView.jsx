import { useMemo } from 'react';
import L from 'leaflet';
import { CircleMarker, MapContainer, Marker, TileLayer, Tooltip, useMapEvents, ZoomControl } from 'react-leaflet';
import { LEVELS, MAP_CENTER, MAP_ZOOM } from '../constants.js';
import { useCategories } from '../context/CategoriesContext.jsx';

const iconCache = new Map();
function pinIcon(icon, level, selected) {
  const key = `${icon}|${level}|${selected}`;
  if (!iconCache.has(key)) {
    const size = selected ? 46 : 36;
    const lvl = LEVELS[level];
    iconCache.set(key, L.divIcon({
      className: 'pin-wrap',
      html: `<div class="pin lvl-${lvl.css}${selected ? ' selected' : ''}"><span class="pin-icon">${icon ?? '📍'}</span><span class="pin-mark">${lvl.mark}</span></div>`,
      iconSize: [size, size],
      iconAnchor: [size / 2, size / 2],
    }));
  }
  return iconCache.get(key);
}

const newPlaceIcon = L.divIcon({
  className: 'pin-wrap', html: '<div class="pin pin-new">+</div>', iconSize: [36, 36], iconAnchor: [18, 18],
});

function MapEvents({ onMapClick, onMove, onLocated, onLocateError }) {
  const map = useMapEvents({
    click: (e) => onMapClick?.(e.latlng),
    moveend: () => onMove?.(map),
    locationfound: (e) => onLocated?.(e.latlng),
    locationerror: () => onLocateError?.(),
  });
  return null;
}

export default function MapView({
  places, selectedId, onSelect, onMapReady, addMode, pendingLatLng, userPos,
  onMapClick, onMove, onLocated, onLocateError,
}) {
  const { categories } = useCategories();
  const markers = useMemo(() => places.map((p) => {
    const selected = p.id === selectedId;
    return (
      <Marker
        key={p.id}
        position={[p.lat, p.lng]}
        icon={pinIcon(categories[p.category]?.icon, p.level, selected)}
        title={`${p.name} — ${LEVELS[p.level].label}`}
        alt={p.name}
        riseOnHover
        zIndexOffset={selected ? 1000 : 0}
        eventHandlers={{ click: () => onSelect(p.id) }}
      />
    );
  }), [places, selectedId, onSelect, categories]);

  return (
    <div className={`map-wrap${addMode ? ' add-mode' : ''}`}>
      <MapContainer center={MAP_CENTER} zoom={MAP_ZOOM} zoomControl={false} ref={onMapReady} id="map">
        <TileLayer
          url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
          maxZoom={19}
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
        />
        <ZoomControl position="topright" zoomInTitle="Acercar" zoomOutTitle="Alejar" />
        <MapEvents onMapClick={onMapClick} onMove={onMove} onLocated={onLocated} onLocateError={onLocateError} />
        {markers}
        {pendingLatLng && <Marker position={pendingLatLng} icon={newPlaceIcon} />}
        {userPos && (
          <CircleMarker center={userPos} radius={8} pathOptions={{ color: '#fff', weight: 3, fillColor: '#1a73e8', fillOpacity: 1 }}>
            <Tooltip>Estás aquí</Tooltip>
          </CircleMarker>
        )}
      </MapContainer>
    </div>
  );
}
