# MegaloFit

App de fitness para Android, minimalista y en cuadrícula, para entrenar **tus** rutinas.
Entrena a lo grande. 💪

## Qué hace ya (v0.1)

- **Catálogo** de más de 630 ejercicios en español, con búsqueda (sin importar tildes) y filtro
  por grupo muscular. Puedes añadir tus propios ejercicios.
  - `assets/exercises.json`: los ~60 de base, escritos a mano (ganan si hay un nombre repetido).
  - `assets/exercises_wger.json`: unos 580 de [wger](https://wger.de), **generados** con
    `python tools/import_wger.py` (filtra los nombres en inglés y los repetidos, junta derecha/izquierda
    y los asigna a nuestros grupos musculares). Para cambiar algo, cambia el script y vuelve a
    ejecutarlo; no edites el JSON a mano.
- **Rutinas**: crea, renombra y borra rutinas. Añade ejercicios desde el catálogo (selección
  múltiple, en el orden en que los tocas) y configura por ejercicio: series, repeticiones **o**
  tiempo de trabajo, y descanso. Reordenar con "Antes / Después". Duración estimada.
- **Temporizador fiable**: Foreground Service + StateFlow. No cuenta ticks: guarda el instante
  en que acaba cada fase (`elapsedRealtime`), así que no se desfasa aunque bloquees el móvil,
  cambies de app o la CPU duerma. Notificación con cuenta atrás y botones Pausa / Saltar /
  Terminar, vibración y pitidos 3-2-1 al cambiar de fase.
- Diseño oscuro, un solo acento lima, todo en `LazyVerticalGrid`.
- **Historial**: cada entrenamiento se guarda solo al terminar (o al cortarlo a medias, si
  hiciste alguna serie). Pestaña *Historial* con los entrenos y cuántos llevas esta semana; en
  cada uno puedes anotar repeticiones y peso por serie. El peso se rellena con el de la última
  vez que hiciste ese ejercicio, así que normalmente solo corriges lo que cambia.

## Cómo abrirlo

1. Instala **Android Studio** (te instala el Android SDK automáticamente).
2. *File → Open* → elige la carpeta `MegaloFit`. Android Studio descargará Gradle 8.11.1 y las
   dependencias (la primera vez tarda unos minutos). Si te pide generar el *Gradle wrapper*, acepta.
3. Conecta tu móvil (con *Depuración USB* activada) o crea un emulador y pulsa ▶ Run.

Tests: `gradlew testDebugUnitTest` o, en Android Studio, clic derecho sobre `app/src/test` → Run.

## Estructura

```
app/src/main/java/com/megalofit/
├── data/        Room: Exercise, Routine, RoutineItem, DAOs, FitRepository
├── timer/       WorkoutEngine (lógica pura, testeable) + WorkoutTimerService (foreground)
├── ui/          Compose: rutinas, editor, catálogo, entrenamiento, tema y componentes
└── util/        Formato de tiempos y búsqueda
```

## Hoja de ruta

- **Fotos de los ejercicios**: wger tiene imagen para ~240 de los suyos y
  [free-exercise-db](https://github.com/yuhonas/free-exercise-db) (dominio público) para 870.
- **Progresión**: gráfica por ejercicio con el peso y el volumen a lo largo del tiempo (los datos
  ya están en el historial).
- **Música**:
  1. Fácil y sin SDK: botones play/pausa/siguiente que controlan *cualquier* reproductor
     (Spotify incluido) enviando eventos multimedia con `AudioManager.dispatchMediaKeyEvent`.
  2. Completo: Spotify App Remote SDK (requiere registrar la app en Spotify for Developers).
- **Salud**: al terminar, guardar un `ExerciseSessionRecord` en **Health Connect**. Zepp,
  Google Fit, Samsung Health, etc. se comunican con Health Connect, así que no hace falta
  integrarse con cada uno.
- Textos en `strings.xml` (ahora están en el código) para poder traducir.

## Créditos

Los ejercicios de `exercises_wger.json` vienen de [wger](https://wger.de) y sus colaboradores,
con licencia [CC-BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) (algunos 3.0 o CC0).
Los textos se han adaptado (sin HTML, nombres unificados, descripciones recortadas). La autoría de
cada uno se muestra en su ficha dentro de la app. Ese archivo de datos se distribuye bajo la misma
licencia.
