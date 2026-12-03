# Graph Report - eclairage  (2026-12-03)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 2913 nodes · 8416 edges · 169 communities (85 shown, 84 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 77 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `1a85341f`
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
- Community 84
- Community 85
- Community 86
- Community 87
- Community 88
- Community 89
- Community 90
- Community 92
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
- Community 120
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

## God Nodes (most connected - your core abstractions)
1. `Enu` - 152 edges
2. `V3` - 105 edges
3. `SessionEvent` - 86 edges
4. `Vec2` - 75 edges
5. `LatLon` - 74 edges
6. `BBox` - 69 edges
7. `SurveyEvent` - 62 edges
8. `Stamp` - 58 edges
9. `NearbyMesh` - 57 edges
10. `LocalTangentPlane` - 54 edges

## Surprising Connections (you probably didn't know these)
- `Fix` --references--> `LatLon`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Platform.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `LiveState` --references--> `TrackingState`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `aimState()` --references--> `TrackingState`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/ui/ArOverlay.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `SurveyPanel()` --references--> `TrackingState`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/ui/SessionScreen.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `trackingLabel()` --references--> `TrackingState`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/ui/SessionScreen.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt

## Import Cycles
- None detected.

## Communities (169 total, 84 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.06
Nodes (27): BarItem(), DrawPanel(), DrawState, EditPanel, EDIT, MOVE, SelectedShape(), SelectedShapeBar() (+19 more)

### Community 1 - "Community 1"
Cohesion: 0.08
Nodes (14): SessionImporter, SessionReader, Streams, SessionStarted, TrackingState, DEGRADED, INITIALIZING, LOST (+6 more)

### Community 2 - "Community 2"
Cohesion: 0.06
Nodes (8): GeoJsonFeatures, GeoJsonSeqWriter, Zones, AudioOffset, GeoJsonClockOffsetTest, GeoJsonExportTest, ZoneEventTest, ZonesTest

### Community 3 - "Community 3"
Cohesion: 0.06
Nodes (10): RecentZone, Repository, ExportResult, ReimportResult, ExportWorker, ExportNames, AddressHistory, SavedAddress (+2 more)

### Community 4 - "Community 4"
Cohesion: 0.08
Nodes (44): AimCue, CalibMark, ForcibleControlPoint, LiveState, Relocalizer, AudioDetection, CalibrationEvent, CalibrationMethod (+36 more)

### Community 5 - "Community 5"
Cohesion: 0.05
Nodes (5): LastDetails, Preset, TapMode, ORIGIN, RECT

### Community 6 - "Community 6"
Cohesion: 0.12
Nodes (13): Calibrator, PoseGeometry, TrajectoryCorrector, Segment, Summary, Enu, LocalObservation, PoseSample (+5 more)

### Community 7 - "Community 7"
Cohesion: 0.05
Nodes (21): arrowIcon(), dashedDot(), dot(), FingerPhase, CANCEL, DOWN, MOVE, UP (+13 more)

### Community 8 - "Community 8"
Cohesion: 0.05
Nodes (17): aimState(), ArControls(), ArLabels(), ArReticle(), LumiTheme(), MapFilters, MapTone, DARK (+9 more)

### Community 9 - "Community 9"
Cohesion: 0.10
Nodes (11): Heard, Round, ChirpDetection, DeviceSyncLog, IdFrame, Decoded, Heard, SyncPairEstimate (+3 more)

### Community 10 - "Community 10"
Cohesion: 0.07
Nodes (9): SurveyPositions, Resolved, Frames, GeoJsonSeq, Releves, ReadResult, Attachment, SurveyEvent (+1 more)

### Community 11 - "Community 11"
Cohesion: 0.08
Nodes (14): cadastreTileSource(), OnlineTileSourceBase, SiteTileCache, tileSourceFor(), OnlineTileSourceBase, OnlineTileSourceBase, downloadZone(), Basemap (+6 more)

### Community 12 - "Community 12"
Cohesion: 0.09
Nodes (18): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+10 more)

### Community 13 - "Community 13"
Cohesion: 0.10
Nodes (21): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+13 more)

### Community 14 - "Community 14"
Cohesion: 0.12
Nodes (13): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+5 more)

### Community 15 - "Community 15"
Cohesion: 0.07
Nodes (8): GpsRecorder, BootInfo, DeviceName, Ids, SitePosition, Fix, LocationListener, SettingsScreen()

### Community 16 - "Community 16"
Cohesion: 0.11
Nodes (19): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, hex(), LoadedExport, SessionExporter, Progress (+11 more)

### Community 17 - "Community 17"
Cohesion: 0.12
Nodes (7): FormatVersions, SessionJournal, CaptationJournalTest, Format01CompatTest, JournalExportTest, LongExportMain, SegmentFormatsTest

### Community 18 - "Community 18"
Cohesion: 0.13
Nodes (26): apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract(), families_in(), iso_to_s(), main(), _norm() (+18 more)

### Community 19 - "Community 19"
Cohesion: 0.09
Nodes (11): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+3 more)

### Community 20 - "Community 20"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 21 - "Community 21"
Cohesion: 0.07
Nodes (3): SensorRecorder, EndpointDiscoveryCallback, SensorEventListener

### Community 22 - "Community 22"
Cohesion: 0.07
Nodes (10): MainActivity, Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro (+2 more)

### Community 23 - "Community 23"
Cohesion: 0.09
Nodes (10): SynchroService, SyncRole2, CAPTATION_ESCLAVE, SAISIE_MAITRE, SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE (+2 more)

### Community 24 - "Community 24"
Cohesion: 0.09
Nodes (11): LsCatalogPicker(), lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line, Poly (+3 more)

### Community 25 - "Community 25"
Cohesion: 0.13
Nodes (15): apply_validated(), _lonlat(), main(), osm_rings(), _read_pairs(), run(), to_dwg(), write_counts_csv() (+7 more)

### Community 26 - "Community 26"
Cohesion: 0.18
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 27 - "Community 27"
Cohesion: 0.19
Nodes (4): NearbyMesh, SimPeer, UiState, VisitEnd

### Community 29 - "Community 29"
Cohesion: 0.15
Nodes (9): OsmClient, Fetched, envelope(), setOrigin(), setRect(), setRects(), BBox, OsmSnapshot (+1 more)

### Community 30 - "Community 30"
Cohesion: 0.10
Nodes (12): PositionStatus, Source, AR, GPS, MANUAL, NONE, Sketch, PolygonTap (+4 more)

### Community 31 - "Community 31"
Cohesion: 0.12
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 32 - "Community 32"
Cohesion: 0.14
Nodes (12): nearbyPermissions(), nearbyPermissionsGranted(), nearbyRadioPermissions(), rememberMeshNowNs(), SynchroBanner(), SynchroJournal(), MasterPanel(), Prerequisites() (+4 more)

### Community 33 - "Community 33"
Cohesion: 0.15
Nodes (5): CorrectedPoint, MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 34 - "Community 34"
Cohesion: 0.12
Nodes (14): LatLon, SiteRects, Handle, E, MOVE, N, NE, NW (+6 more)

### Community 36 - "Community 36"
Cohesion: 0.17
Nodes (3): ArGeometry, PlaneEq, ArGeometryTest

### Community 37 - "Community 37"
Cohesion: 0.15
Nodes (8): OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 38 - "Community 38"
Cohesion: 0.21
Nodes (14): dxf_to_features(), feature(), make_package(), make_template(), args(), ins_by_id(), test_alias_one_block_name(), test_empty_session_truncated_line_attrib_polyline_no_position() (+6 more)

### Community 39 - "Community 39"
Cohesion: 0.18
Nodes (5): Vec2, TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest

### Community 40 - "Community 40"
Cohesion: 0.12
Nodes (14): collect(), azimuth_to_rotation(), convergence_deg(), l93_to_lonlat(), local_to_lonlat(), lonlat_to_l93(), _az_diff(), merge() (+6 more)

### Community 41 - "Community 41"
Cohesion: 0.17
Nodes (3): ArMeasure, ArSymbols, ArDonneesTest

### Community 42 - "Community 42"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 43 - "Community 43"
Cohesion: 0.16
Nodes (3): SegmentedAppender, NdjsonAppender, JournalSegmentsTest

### Community 45 - "Community 45"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 46 - "Community 46"
Cohesion: 0.19
Nodes (3): LsCatalog, LsItem, LsText

### Community 47 - "Community 47"
Cohesion: 0.12
Nodes (4): BoundedApproximater, MapPrefs, SiteTileProvider, TileCachePolicy

### Community 48 - "Community 48"
Cohesion: 0.18
Nodes (4): ImuSample, ExportZipTest, WeightBudgetTest, S

### Community 49 - "Community 49"
Cohesion: 0.12
Nodes (3): drawLsGlyph(), LsSymbol(), ToolIcons

### Community 51 - "Community 51"
Cohesion: 0.15
Nodes (8): SynchroPeerCard(), SyncDisplay, Banner, Level, ERROR, OK, WAIT, SyncDisplayTest

### Community 53 - "Community 53"
Cohesion: 0.15
Nodes (15): Capture, CAPTURING, IDLE, STOPPED, ClockAlign, ClockSample, Frame, NOT_SHARED (+7 more)

### Community 54 - "Community 54"
Cohesion: 0.18
Nodes (13): _add_annotation(), _attr_values(), DxfOptions, DxfStats, _ensure_attdefs(), generate(), _legend(), _remove_geodata() (+5 more)

### Community 55 - "Community 55"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 56 - "Community 56"
Cohesion: 0.20
Nodes (8): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, MasterMesh, MeshLog, SyncMeshScreenTest, SyncMeshTest

### Community 57 - "Community 57"
Cohesion: 0.21
Nodes (4): HeardChirp, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 58 - "Community 58"
Cohesion: 0.17
Nodes (4): ControlPointFeatures, Repere, rd(), Angles

### Community 59 - "Community 59"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 60 - "Community 60"
Cohesion: 0.21
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 61 - "Community 61"
Cohesion: 0.18
Nodes (5): Clock, StampFactory, TimeMath, TimeTest, Clock

### Community 62 - "Community 62"
Cohesion: 0.17
Nodes (9): CalibrationSolver, GnssClassifier, GnssObservation, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds (+1 more)

### Community 63 - "Community 63"
Cohesion: 0.18
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 65 - "Community 65"
Cohesion: 0.18
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 66 - "Community 66"
Cohesion: 0.19
Nodes (9): bundle(), e(), i(), init(), memory(), rotate(), screen(), set (+1 more)

### Community 67 - "Community 67"
Cohesion: 0.19
Nodes (3): LsCatalogException, LsRecents, LsCatalogTest

### Community 68 - "Community 68"
Cohesion: 0.24
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 69 - "Community 69"
Cohesion: 0.32
Nodes (15): MeshMsg, ClockInfo, Hello, Media, Ping, Pong, Sensors, StartCapture (+7 more)

### Community 71 - "Community 71"
Cohesion: 0.28
Nodes (7): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents, Similarity2D

### Community 72 - "Community 72"
Cohesion: 0.28
Nodes (4): ControlPointCheck, Refusal, ControlPoint, FieldAnomaliesTest

### Community 73 - "Community 73"
Cohesion: 0.21
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 74 - "Community 74"
Cohesion: 0.23
Nodes (7): CatalogEntry, EquipmentCatalog, LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED

### Community 76 - "Community 76"
Cohesion: 0.24
Nodes (3): Wgs84, Ecef, GeoTest

### Community 77 - "Community 77"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 79 - "Community 79"
Cohesion: 0.24
Nodes (3): DragMove, ScreenProjection, DragMoveTest

### Community 80 - "Community 80"
Cohesion: 0.29
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 85 - "Community 85"
Cohesion: 0.29
Nodes (3): AudioSync, DeviceInfo, LastRound

### Community 88 - "Community 88"
Cohesion: 0.33
Nodes (3): OsmFeature, OsmSelection, Footprint

### Community 90 - "Community 90"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 95 - "Community 95"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 96 - "Community 96"
Cohesion: 0.22
Nodes (9): publier_sans_maestro, on, push, workflow_dispatch, default, description, type, branches (+1 more)

### Community 97 - "Community 97"
Cohesion: 0.25
Nodes (8): Mode, CALIBRATE, DRAW, EXPORT, NONE, RELOCALIZE, SURVEY, SYNC

### Community 101 - "Community 101"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 102 - "Community 102"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 104 - "Community 104"
Cohesion: 0.33
Nodes (5): SupportFromTilt, Support, MUR, PLAFOND, SOL

### Community 105 - "Community 105"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 106 - "Community 106"
Cohesion: 0.40
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 107 - "Community 107"
Cohesion: 0.67
Nodes (3): ArPlaneDiagnose, PlaneDesc, Stats

### Community 108 - "Community 108"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

## Knowledge Gaps
- **151 isolated node(s):** `Grazing`, `Miss`, `Grazing`, `NoTarget`, `ToComplete` (+146 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 619 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **84 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `LatLon` connect `Community 34` to `Community 1`, `Community 3`, `Community 4`, `Community 5`, `Community 6`, `Community 7`, `Community 13`, `Community 15`, `Community 16`, `Community 28`, `Community 29`, `Community 30`, `Community 33`, `Community 37`, `Community 71`, `Community 76`, `Community 79`, `Community 80`, `Community 88`, `Community 93`?**
  _High betweenness centrality (0.080) - this node is a cross-community bridge._
- **What connects `Grazing`, `Miss`, `Grazing` to the rest of the system?**
  _151 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.055661729574773056 - nodes in this community are weakly interconnected._
- **Why does `Enu` connect `Community 6` to `Community 0`, `Community 1`, `Community 2`, `Community 4`, `Community 5`, `Community 10`, `Community 13`, `Community 14`, `Community 16`, `Community 17`, `Community 19`, `Community 20`, `Community 26`, `Community 28`, `Community 29`, `Community 30`, `Community 33`, `Community 41`, `Community 48`, `Community 71`, `Community 76`, `Community 79`, `Community 84`, `Community 88`?**
  _High betweenness centrality (0.070) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.07839506172839507 - nodes in this community are weakly interconnected._
- **Why does `SessionScreen()` connect `Community 13` to `Community 0`, `Community 3`, `Community 6`, `Community 7`, `Community 8`, `Community 10`, `Community 22`, `Community 24`, `Community 27`, `Community 30`, `Community 31`, `Community 32`, `Community 34`, `Community 39`, `Community 41`, `Community 59`, `Community 79`, `Community 88`, `Community 103`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.0636030636030636 - nodes in this community are weakly interconnected._