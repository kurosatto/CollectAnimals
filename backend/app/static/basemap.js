// The background map under every Leaflet map (Parks, the capture place editor, the Android
// parks map). USGS The National Map is public domain but only covers the United States, so
// places elsewhere (Europe, Singapore) get OpenFreeMap: OpenStreetMap data, free with no key,
// commercial use allowed. Its tiles are vector tiles, drawn by MapLibre GL, which is loaded
// only when such a map is first shown. If it can't load (offline, no WebGL), the map still
// shows the place's outline and its pins.
const USGS_TILES = "https://basemap.nationalmap.gov/arcgis/rest/services/USGSTopo/MapServer/tile/{z}/{y}/{x}";
const USGS_ATTRIBUTION = 'Map: <a href="https://www.usgs.gov/programs/national-geospatial-program/national-map">USGS The National Map</a>';
const OFM_STYLE = "https://tiles.openfreemap.org/styles/liberty";
const OFM_ATTRIBUTION = '<a href="https://openfreemap.org">OpenFreeMap</a> © <a href="https://www.openmaptiles.org/">OpenMapTiles</a>'
  + ' Data from <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>';

// Every US place (with Alaska, Hawaii and Puerto Rico) lies west of 60° W; no other game place does.
function usgsCovers(b) { return (b.west + b.east) / 2 < -60; }

let maplibreReady = null;
function loadMaplibre(base) {
  if (!maplibreReady) {
    const css = document.createElement("link");
    css.rel = "stylesheet"; css.href = base + "vendor/maplibre/maplibre-gl.css";
    document.head.append(css);
    const script = (src) => new Promise((ok, fail) => {
      const s = document.createElement("script");
      s.src = src; s.onload = ok; s.onerror = fail;
      document.head.append(s);
    });
    maplibreReady = script(base + "vendor/maplibre/maplibre-gl.js")
      .then(() => script(base + "vendor/maplibre/leaflet-maplibre-gl.js"))
      .catch((e) => { maplibreReady = null; throw e; });
  }
  return maplibreReady;
}

// Adds the right background to `map` for a place with these bounds ({west, east, south, north}).
// `base` is where the static files are ("/" on the website, "" in the Android app).
// Returns a handle whose remove() takes the background off again (it may still be loading).
function addBasemap(map, bounds, base = "/") {
  const handle = { usgs: usgsCovers(bounds), layer: null, gone: false,
    remove() { this.gone = true; if (this.layer) this.layer.remove(); } };
  if (handle.usgs) {
    handle.layer = L.tileLayer(USGS_TILES, { maxZoom: 17, maxNativeZoom: 16, attribution: USGS_ATTRIBUTION }).addTo(map);
    return handle;
  }
  loadMaplibre(base).then(() => {
    if (handle.gone) return;
    try { handle.layer = L.maplibreGL({ style: OFM_STYLE, attributionControl: { customAttribution: OFM_ATTRIBUTION }, interactive: false }).addTo(map); }
    catch (e) { console.warn("Background map unavailable:", e); }
  }).catch(() => {});
  return handle;
}
