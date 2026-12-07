# AccessMap — Accesibilidad urbana

Mapa colaborativo de lugares accesibles: rampas, elevadores, baños adaptados y otros servicios.

**Problema:** las personas con discapacidad no saben de antemano qué establecimientos tienen instalaciones accesibles.
**Solución:** la comunidad registra lugares, deja reseñas y reporta problemas en un mapa compartido.

## Cómo ejecutarlo

No necesita instalación. Abre `index.html` en el navegador (requiere internet para cargar Leaflet y el mapa de OpenStreetMap).

Si quieres usar "Mi ubicación", sírvelo desde un servidor local (la geolocalización no funciona con `file://` en algunos navegadores):

```bash
npx serve .        # o: python -m http.server 8000
```

## Funciones

| Función | Descripción |
|---|---|
| **Mapa** | Pines por categoría, con color **y** símbolo según el nivel (✓ accesible, ! parcial, ✕ no accesible, ? sin datos), para no depender solo del color. |
| **Filtros** | Por instalación (rampa, elevador, baño, estacionamiento, puertas anchas, braille, LSM, perro guía), nivel y categoría. También hay búsqueda por nombre o dirección. |
| **Ficha del lugar** | Estado de accesibilidad, instalaciones (Sí / No / Sin datos), el baño adaptado más cercano, cómo llegar y la opción de compartir. |
| **Reseñas** | Calificación de 1 a 5 estrellas y comentario. |
| **Reportes comunitarios** | Avisos de rampas bloqueadas, elevadores fuera de servicio, etc. Vista global de reportes abiertos y resueltos. |
| **Agregar lugar** | Clic en el mapa → formulario. El nivel se puede calcular automáticamente a partir de las instalaciones. |

La interfaz también es accesible: se puede usar con teclado, tiene etiquetas ARIA, un enlace para saltar al panel, respeta `prefers-reduced-motion` y se adapta a móvil.

## Estructura

```
index.html      Estructura y diálogos
css/styles.css  Estilos
js/data.js      Catálogos (instalaciones, niveles, categorías) y datos de ejemplo
js/app.js       Lógica: mapa, filtros, detalle, reseñas, reportes y alta de lugares
```

Los datos se guardan en `localStorage`. Los lugares de ejemplo son **ficticios** y están en el centro de Cuernavaca. "Acerca de → Restablecer" vuelve a los datos de ejemplo.

## Siguientes pasos sugeridos

- Backend (p. ej. Node + PostgreSQL/PostGIS o Firebase) para compartir los datos entre usuarios.
- Cuentas de usuario y moderación de reportes.
- Fotos de los accesos.
- Importar lugares de OpenStreetMap (etiqueta `wheelchair=*`).
