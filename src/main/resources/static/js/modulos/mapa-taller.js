/* =========================================================
   MZ Sublimaciones — Mapa del taller con OpenStreetMap + Leaflet
   100% gratuito, sin API key ni tarjeta, listo para producción.
   ========================================================= */
(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.MapaTallerOsm = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  function construirUrlOpenStreetMap(lat, lng, zoom) {
    const z = Math.max(3, Math.min(19, Math.round(Number(zoom) || 17)));
    const latNum = Number(lat);
    const lngNum = Number(lng);
    if (!Number.isFinite(latNum) || !Number.isFinite(lngNum)) return '';
    return `https://www.openstreetmap.org/?mlat=${latNum.toFixed(7)}&mlon=${lngNum.toFixed(7)}#map=${z}/${latNum.toFixed(7)}/${lngNum.toFixed(7)}`;
  }

  function construirConfigMapaOsm(dataset) {
    const src = dataset || {};
    const lat = Number(src.mapLat);
    const lng = Number(src.mapLng);
    const zoomRaw = Number(src.mapZoom);
    const zoom = Number.isFinite(zoomRaw) ? Math.max(3, Math.min(19, Math.round(zoomRaw))) : 17;
    const address = String(src.mapAddress || 'Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina').trim();
    const valido = Number.isFinite(lat) && Math.abs(lat) <= 90 && Number.isFinite(lng) && Math.abs(lng) <= 180;
    const osmUrl = String(src.mapOsmUrl || '').trim() || (valido ? construirUrlOpenStreetMap(lat, lng, zoom) : '');
    const directionsUrl = String(src.mapDirectionsUrl || '').trim();

    return {
      lat,
      lng,
      zoom,
      address,
      osmUrl,
      directionsUrl,
      valido
    };
  }

  if (typeof document !== 'undefined') {
    const container = document.getElementById('contactoMapContainer');
    const canvas = document.getElementById('contactoMapCanvas');
    const fallback = document.getElementById('contactoMapFallback');

    if (container && canvas) {
      const config = construirConfigMapaOsm(container.dataset);
      let initialized = false;

      function buildPopupElement() {
        const box = document.createElement('div');
        box.className = 'contacto-map-info';

        const titleEl = document.createElement('strong');
        titleEl.textContent = 'MZ Sublimaciones';
        box.appendChild(titleEl);

        const addrEl = document.createElement('p');
        addrEl.textContent = config.address;
        box.appendChild(addrEl);

        const linksRow = document.createElement('div');
        linksRow.className = 'contacto-map-info__links';

        if (config.osmUrl) {
          const osmLink = document.createElement('a');
          osmLink.href = config.osmUrl;
          osmLink.target = '_blank';
          osmLink.rel = 'noopener noreferrer';
          osmLink.textContent = 'Ver en OpenStreetMap';
          linksRow.appendChild(osmLink);
        }

        if (config.directionsUrl) {
          const dirLink = document.createElement('a');
          dirLink.href = config.directionsUrl;
          dirLink.target = '_blank';
          dirLink.rel = 'noopener noreferrer';
          dirLink.textContent = 'Cómo llegar';
          linksRow.appendChild(dirLink);
        }

        if (linksRow.children.length > 0) {
          box.appendChild(linksRow);
        }

        return box;
      }

      function activarEstilosLeaflet() {
        const link = document.getElementById('leafletCssLink');
        if (link && link.media !== 'all') {
          link.media = 'all';
        }
      }

      function inicializarMapaOsm() {
        activarEstilosLeaflet();
        if (initialized || !config.valido) return;
        if (typeof window === 'undefined' || typeof window.L !== 'object' || !window.L) {
          return;
        }
        initialized = true;

        try {
          const L = window.L;
          canvas.hidden = false;
          if (fallback) fallback.hidden = true;

          const map = L.map(canvas, {
            center: [config.lat, config.lng],
            zoom: config.zoom,
            scrollWheelZoom: false
          });

          L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
            maxZoom: 19,
            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a> contributors'
          }).addTo(map);

          const icon = L.divIcon({
            className: 'mz-osm-pin-wrap',
            html: '<span class="mz-osm-pin" aria-hidden="true"></span>',
            iconSize: [28, 28],
            iconAnchor: [14, 14],
            popupAnchor: [0, -14]
          });

          const marker = L.marker([config.lat, config.lng], {
            icon: icon,
            title: `MZ Sublimaciones — ${config.address}`
          }).addTo(map);

          marker.bindPopup(buildPopupElement()).openPopup();

          if (typeof window.requestAnimationFrame === 'function') {
            window.requestAnimationFrame(() => map.invalidateSize());
          }
          if (typeof window.addEventListener === 'function') {
            window.addEventListener('resize', () => map.invalidateSize(), { passive: true });
          }
        } catch (err) {
          canvas.hidden = true;
          if (fallback) fallback.hidden = false;
        }
      }

      function arrancarCuandoVisible() {
        if (!config.valido) return;
        if (typeof IntersectionObserver === 'function') {
          const observer = new IntersectionObserver(
            (entries) => {
              if (entries.some((entry) => entry.isIntersecting)) {
                observer.disconnect();
                inicializarMapaOsm();
              }
            },
            { rootMargin: '250px' }
          );
          observer.observe(container);
        } else {
          inicializarMapaOsm();
        }
      }

      if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', arrancarCuandoVisible, { once: true });
      } else {
        arrancarCuandoVisible();
      }
    }
  }

  return {
    construirConfigMapaOsm: construirConfigMapaOsm,
    construirUrlOpenStreetMap: construirUrlOpenStreetMap
  };
});
