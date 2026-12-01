# Graph Report - eclairage  (2026-12-01)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 2867 nodes · 8263 edges · 181 communities (94 shown, 87 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 75 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `818c0856`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Community 0
- Community 1
- Community 2
- Community 3
- Community 4
- Community 5
- Community 6
- Community 7
- Community 8
- Community 9
- Community 10
- Community 11
- Community 12
- Community 13
- Community 14
- Community 15
- Community 16
- Community 17
- Community 18
- Community 19
- Community 20
- Community 21
- Community 22
- Community 23
- Community 24
- Community 25
- Community 26
- Community 27
- Community 28
- Community 29
- Community 30
- Community 31
- Community 32
- Community 33
- Community 34
- Community 35
- Community 36
- Community 37
- Community 38
- Community 39
- Community 40
- Community 41
- Community 42
- Community 43
- Community 44
- Community 45
- Community 46
- Community 47
- Community 48
- Community 49
- Community 50
- Community 51
- Community 52
- Community 53
- Community 54
- Community 55
- Community 56
- Community 57
- Community 58
- Community 59
- Community 60
- Community 61
- Community 62
- Community 63
- Community 64
- Community 65
- Community 66
- Community 67
- Community 68
- Community 69
- Community 70
- Community 71
- Community 72
- Community 73
- Community 74
- Community 75
- Community 76
- Community 77
- Community 78
- Community 79
- Community 80
- Community 81
- Community 82
- Community 83
- Community 85
- Community 86
- Community 87
- Community 88
- Community 89
- Community 90
- Community 91
- Community 92
- Community 93
- Community 94
- Community 95
- Community 96
- Community 97
- Community 98
- Community 99
- Community 100
- Community 101
- Community 102
- Community 103
- Community 104
- Community 105
- Community 106
- Community 107
- Community 108
- Community 109
- Community 110
- Community 111
- Community 112
- Community 113
- Community 114
- Community 115
- Community 116
- Community 117
- Community 118
- Community 119
- Community 121
- Community 122
- Community 123
- Community 124
- Community 125
- Community 126
- Community 127
- Community 128
- Community 129
- Community 130
- Community 131
- Community 132
- Community 133
- Community 134
- Community 135
- Community 136
- Community 137
- Community 138
- Community 139
- Community 140
- Community 141
- Community 142
- Community 143
- Community 144
- Community 145
- Community 146
- Community 147
- Community 148
- Community 149
- Community 150
- Community 151
- Community 152
- Community 153
- Community 154
- Community 155
- Community 156
- Community 157
- Community 158
- Community 159
- Community 160
- Community 161
- Community 162
- Community 163
- Community 164
- Community 165
- Community 166
- Community 167
- Community 168
- Community 169
- Community 170
- Community 171

## God Nodes (most connected - your core abstractions)
1. `Enu` - 146 edges
2. `V3` - 105 edges
3. `SessionEvent` - 86 edges
4. `Vec2` - 75 edges
5. `LatLon` - 73 edges
6. `BBox` - 69 edges
7. `SurveyEvent` - 62 edges
8. `Stamp` - 58 edges
9. `NearbyMesh` - 57 edges
10. `LocalTangentPlane` - 52 edges

## Surprising Connections (you probably didn't know these)
- `Fix` --references--> `LatLon`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Platform.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `LiveState` --references--> `LocalObservation`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `ForcibleControlPoint` --references--> `PoseSample`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `LiveState` --references--> `PoseSample`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `ForcibleControlPoint` --references--> `ReferencePoint`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt

## Import Cycles
- None detected.

## Communities (181 total, 87 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.10
Nodes (17): Calibrator, PoseGeometry, Relocalizer, TrajectoryCorrector, Segment, Summary, CrsInfo, LocalTangentPlane (+9 more)

### Community 1 - "Community 1"
Cohesion: 0.06
Nodes (20): lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line, Poly, Rect (+12 more)

### Community 2 - "Community 2"
Cohesion: 0.06
Nodes (3): LastDetails, Preset, LsCatalogPicker()

### Community 3 - "Community 3"
Cohesion: 0.10
Nodes (32): AimCue, CalibMark, ForcibleControlPoint, LiveState, AudioDetection, ControlPoint, ControlPointEvent, ControlPointRemoved (+24 more)

### Community 4 - "Community 4"
Cohesion: 0.08
Nodes (19): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+11 more)

### Community 5 - "Community 5"
Cohesion: 0.07
Nodes (8): SurveyPositions, Resolved, ControlPointFeatures, Repere, rd(), Releves, Attachment, SurveyEvent

### Community 6 - "Community 6"
Cohesion: 0.12
Nodes (8): GeoJsonSeq, TrackingState, DEGRADED, INITIALIZING, LOST, STOPPED, TRACKING, UNAVAILABLE

### Community 7 - "Community 7"
Cohesion: 0.10
Nodes (21): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+13 more)

### Community 8 - "Community 8"
Cohesion: 0.09
Nodes (16): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, hex(), LoadedExport, SessionManifest, sha256() (+8 more)

### Community 9 - "Community 9"
Cohesion: 0.14
Nodes (5): NearbyMesh, SimPeer, SlaveRecorder, UiState, VisitEnd

### Community 10 - "Community 10"
Cohesion: 0.11
Nodes (13): Chirp, ChirpDetection, ChirpDetector, DeviceSyncLog, IdFrame, Decoded, MultiChirp, Heard (+5 more)

### Community 12 - "Community 12"
Cohesion: 0.11
Nodes (9): Enu, Footprint, Sketch, PolygonTap, ADD, CLOSE, IGNORE, Zones (+1 more)

### Community 13 - "Community 13"
Cohesion: 0.14
Nodes (11): SessionJournal, SessionReader, Streams, ImuSample, SessionStarted, CaptationJournalTest, JournalSegmentsTest, LongExportMemoryTest (+3 more)

### Community 14 - "Community 14"
Cohesion: 0.12
Nodes (7): FormatVersions, SessionExporter, Progress, SessionImporter, Format01CompatTest, JournalExportTest, LongExportMain

### Community 15 - "Community 15"
Cohesion: 0.13
Nodes (26): apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract(), families_in(), iso_to_s(), main(), _norm() (+18 more)

### Community 16 - "Community 16"
Cohesion: 0.06
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 17 - "Community 17"
Cohesion: 0.06
Nodes (4): AndroidClock, EndpointDiscoveryCallback, LocationListener, rememberMeshNowNs()

### Community 18 - "Community 18"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 19 - "Community 19"
Cohesion: 0.12
Nodes (19): BarItem(), DrawPanel(), DrawState, EditPanel, EDIT, MOVE, SelectedShape(), SelectedShapeBar() (+11 more)

### Community 20 - "Community 20"
Cohesion: 0.09
Nodes (6): BootInfo, DeviceInfo, DeviceName, Ids, LocationListener, SettingsScreen()

### Community 21 - "Community 21"
Cohesion: 0.11
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 22 - "Community 22"
Cohesion: 0.18
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 23 - "Community 23"
Cohesion: 0.13
Nodes (9): CalibrationEvent, CalibrationMethod, MULTI_POINT, ONE_POINT_HEADING, TWO_POINTS, TWO_POINTS_KNOWN_DISTANCE, TrackingStateChanged, TimeBase (+1 more)

### Community 24 - "Community 24"
Cohesion: 0.07
Nodes (4): LayerGroup, MapArrow, MapLayers, MapListener

### Community 25 - "Community 25"
Cohesion: 0.11
Nodes (10): SynchroService, SyncRole2, CAPTATION_ESCLAVE, SAISIE_MAITRE, SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE (+2 more)

### Community 26 - "Community 26"
Cohesion: 0.08
Nodes (8): LumiTheme(), themeBackground(), ThemeMode, DAY, NIGHT, NIGHT_RED, ThemePrefs, ThemeToggle()

### Community 27 - "Community 27"
Cohesion: 0.16
Nodes (6): Similarity2D, Vec2, TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest

### Community 28 - "Community 28"
Cohesion: 0.11
Nodes (8): ZoneDownload, GnssClassifier, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds, SolverSettings

### Community 29 - "Community 29"
Cohesion: 0.19
Nodes (16): l93_to_lonlat(), dxf_to_features(), feature(), make_package(), make_template(), args(), ins_by_id(), test_alias_one_block_name() (+8 more)

### Community 30 - "Community 30"
Cohesion: 0.14
Nodes (14): SitePosition, Fix, nearbyPermissions(), nearbyPermissionsGranted(), nearbyRadioPermissions(), SynchroBanner(), SynchroJournal(), SynchroPeerCard() (+6 more)

### Community 31 - "Community 31"
Cohesion: 0.15
Nodes (5): CorrectedPoint, MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 32 - "Community 32"
Cohesion: 0.16
Nodes (3): ArGeometry, PlaneEq, ArGeometryTest

### Community 33 - "Community 33"
Cohesion: 0.11
Nodes (13): SiteRects, Handle, E, MOVE, N, NE, NW, S (+5 more)

### Community 35 - "Community 35"
Cohesion: 0.18
Nodes (3): GeoJsonFeatures, GeoJsonSeqWriter, GeoJsonExportTest

### Community 36 - "Community 36"
Cohesion: 0.15
Nodes (8): OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 38 - "Community 38"
Cohesion: 0.19
Nodes (6): Repository, ExportResult, ReimportResult, HomeScreen(), Frames, Site

### Community 39 - "Community 39"
Cohesion: 0.16
Nodes (9): MapContent, MapLine, MapPoint, LatLon, Wgs84, Ecef, DragMove, ScreenProjection (+1 more)

### Community 40 - "Community 40"
Cohesion: 0.16
Nodes (6): SupportFromTilt, Support, MUR, PLAFOND, SOL, SupportFromTiltTest

### Community 42 - "Community 42"
Cohesion: 0.16
Nodes (5): shapeLines(), shapePoints(), ShapeEvent, Shapes, ShapesDetailsTest

### Community 43 - "Community 43"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 44 - "Community 44"
Cohesion: 0.17
Nodes (16): _add_annotation(), _attr_values(), DxfOptions, DxfStats, _ensure_attdefs(), generate(), _legend(), _remove_geodata() (+8 more)

### Community 45 - "Community 45"
Cohesion: 0.12
Nodes (4): BoundedApproximater, MapPrefs, SiteTileProvider, TileCachePolicy

### Community 46 - "Community 46"
Cohesion: 0.12
Nodes (4): GpsRecorder, SensorRecorder, SensorEventListener, StampFactory

### Community 47 - "Community 47"
Cohesion: 0.23
Nodes (4): OsmClient, Fetched, BBox, OsmSnapshot

### Community 48 - "Community 48"
Cohesion: 0.12
Nodes (3): drawLsGlyph(), LsSymbol(), ToolIcons

### Community 49 - "Community 49"
Cohesion: 0.19
Nodes (11): apply_validated(), collect(), _lonlat(), main(), osm_rings(), _read_pairs(), run(), to_dwg() (+3 more)

### Community 50 - "Community 50"
Cohesion: 0.14
Nodes (9): Aim, Ray, Grazing, Miss, AimResult, Grazing, NoTarget, ToComplete (+1 more)

### Community 51 - "Community 51"
Cohesion: 0.20
Nodes (3): LsCatalog, LsItem, LsText

### Community 52 - "Community 52"
Cohesion: 0.17
Nodes (5): Plane, At, Hit, V3, ArMeasure

### Community 53 - "Community 53"
Cohesion: 0.14
Nodes (15): Capture, CAPTURING, IDLE, STOPPED, ClockAlign, ClockSample, Frame, NOT_SHARED (+7 more)

### Community 54 - "Community 54"
Cohesion: 0.18
Nodes (8): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, MasterMesh, MeshLog, SyncMeshScreenTest, SyncMeshTest

### Community 55 - "Community 55"
Cohesion: 0.20
Nodes (3): AddressHistory, SavedAddress, AddressHistoryTest

### Community 56 - "Community 56"
Cohesion: 0.20
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 57 - "Community 57"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 58 - "Community 58"
Cohesion: 0.24
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 60 - "Community 60"
Cohesion: 0.18
Nodes (9): bundle(), e(), i(), init(), memory(), rotate(), screen(), set (+1 more)

### Community 61 - "Community 61"
Cohesion: 0.17
Nodes (4): aimState(), ArControls(), ArLabels(), ArReticle()

### Community 62 - "Community 62"
Cohesion: 0.15
Nodes (10): cadastreTileSource(), OnlineTileSourceBase, tileSourceFor(), OnlineTileSourceBase, OnlineTileSourceBase, Basemap, ESRI, IGN_ORTHO (+2 more)

### Community 63 - "Community 63"
Cohesion: 0.16
Nodes (8): arrowIcon(), dashedDot(), dot(), Gesture, gp(), OsmMap(), TilesOverlay, tappableDot()

### Community 64 - "Community 64"
Cohesion: 0.18
Nodes (3): LsCatalogException, LsRecents, LsCatalogTest

### Community 65 - "Community 65"
Cohesion: 0.22
Nodes (3): OsmFeature, OsmSelection, Etape2Test

### Community 66 - "Community 66"
Cohesion: 0.18
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 68 - "Community 68"
Cohesion: 0.18
Nodes (7): SyncDisplay, Banner, Level, ERROR, OK, WAIT, SyncDisplayTest

### Community 69 - "Community 69"
Cohesion: 0.24
Nodes (4): HeardChirp, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 70 - "Community 70"
Cohesion: 0.14
Nodes (7): azimuth_to_rotation(), convergence_deg(), fit_similarity(), local_to_lonlat(), Similarity, test_azimuth_reference_on_a_meridian(), test_convergence_and_rotation()

### Community 71 - "Community 71"
Cohesion: 0.18
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 72 - "Community 72"
Cohesion: 0.18
Nodes (4): AudioSync, Heard, Round, LastRound

### Community 73 - "Community 73"
Cohesion: 0.19
Nodes (9): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+1 more)

### Community 74 - "Community 74"
Cohesion: 0.24
Nodes (3): downloadZone(), TileMath, BasemapsTest

### Community 76 - "Community 76"
Cohesion: 0.32
Nodes (15): MeshMsg, ClockInfo, Hello, Media, Ping, Pong, Sensors, StartCapture (+7 more)

### Community 77 - "Community 77"
Cohesion: 0.18
Nodes (4): Clock, TimeMath, TimeTest, Clock

### Community 79 - "Community 79"
Cohesion: 0.26
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 80 - "Community 80"
Cohesion: 0.28
Nodes (4): ControlPointCheck, Refusal, ControlPoint, FieldAnomaliesTest

### Community 82 - "Community 82"
Cohesion: 0.21
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 83 - "Community 83"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 85 - "Community 85"
Cohesion: 0.26
Nodes (6): alias_map(), _find_root(), load_package(), normalise(), read_geojsonl(), sha256()

### Community 86 - "Community 86"
Cohesion: 0.29
Nodes (6): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents

### Community 88 - "Community 88"
Cohesion: 0.29
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 92 - "Community 92"
Cohesion: 0.29
Nodes (4): ArPlaneDiagnose, PlaneDesc, Stats, ArPlaneDiagnoseTest

### Community 99 - "Community 99"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 101 - "Community 101"
Cohesion: 0.22
Nodes (6): PositionStatus, Source, AR, GPS, MANUAL, NONE

### Community 103 - "Community 103"
Cohesion: 0.25
Nodes (7): Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro

### Community 104 - "Community 104"
Cohesion: 0.28
Nodes (5): envelope(), setOrigin(), setRect(), setRects(), Bboxes

### Community 107 - "Community 107"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 108 - "Community 108"
Cohesion: 0.22
Nodes (9): publier_sans_maestro, on, push, workflow_dispatch, default, description, type, branches (+1 more)

### Community 109 - "Community 109"
Cohesion: 0.25
Nodes (8): Mode, CALIBRATE, DRAW, EXPORT, NONE, RELOCALIZE, SURVEY, SYNC

### Community 110 - "Community 110"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 111 - "Community 111"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 113 - "Community 113"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 114 - "Community 114"
Cohesion: 0.33
Nodes (5): MapFilters, MapTone, DARK, NORMAL, RED

### Community 115 - "Community 115"
Cohesion: 0.33
Nodes (5): LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED

### Community 117 - "Community 117"
Cohesion: 0.40
Nodes (5): FingerPhase, CANCEL, DOWN, MOVE, UP

### Community 119 - "Community 119"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

### Community 121 - "Community 121"
Cohesion: 0.67
Nodes (3): TapMode, ORIGIN, RECT

## Knowledge Gaps
- **151 isolated node(s):** `Home`, `NewSite`, `Settings`, `Synchro`, `AboveFloor` (+146 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 612 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **87 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Enu` connect `Community 12` to `Community 0`, `Community 1`, `Community 2`, `Community 3`, `Community 5`, `Community 6`, `Community 7`, `Community 8`, `Community 13`, `Community 14`, `Community 18`, `Community 19`, `Community 22`, `Community 23`, `Community 27`, `Community 28`, `Community 31`, `Community 35`, `Community 39`, `Community 41`, `Community 42`, `Community 47`, `Community 50`, `Community 65`, `Community 67`, `Community 81`, `Community 86`, `Community 87`, `Community 90`, `Community 102`?**
  _High betweenness centrality (0.065) - this node is a cross-community bridge._
- **What connects `Home`, `NewSite`, `Settings` to the rest of the system?**
  _151 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.09811181044057757 - nodes in this community are weakly interconnected._
- **Why does `V3` connect `Community 52` to `Community 32`, `Community 1`, `Community 0`, `Community 3`, `Community 5`, `Community 6`, `Community 71`, `Community 40`, `Community 41`, `Community 16`, `Community 50`, `Community 86`, `Community 57`, `Community 61`?**
  _High betweenness centrality (0.058) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.061815336463223784 - nodes in this community are weakly interconnected._
- **Why does `BBox` connect `Community 47` to `Community 2`, `Community 3`, `Community 6`, `Community 24`, `Community 28`, `Community 33`, `Community 36`, `Community 38`, `Community 39`, `Community 45`, `Community 63`, `Community 65`, `Community 74`, `Community 79`, `Community 84`, `Community 86`, `Community 88`, `Community 93`, `Community 94`, `Community 104`?**
  _High betweenness centrality (0.047) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.05727644652250146 - nodes in this community are weakly interconnected._