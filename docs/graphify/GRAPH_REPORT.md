# Graph Report - eclairage  (2026-12-08)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3164 nodes · 9258 edges · 191 communities (92 shown, 99 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 110 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `32351493`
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
- Community 120
- Community 121
- Community 122
- Community 123
- Community 124
- Community 125
- Community 126
- Community 128
- Community 129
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
- Community 172
- Community 173
- Community 174
- Community 175
- Community 176
- Community 177
- Community 178
- Community 179
- Community 180
- Community 181

## God Nodes (most connected - your core abstractions)
1. `Enu` - 163 edges
2. `V3` - 130 edges
3. `SessionEvent` - 86 edges
4. `Vec2` - 86 edges
5. `LatLon` - 81 edges
6. `BBox` - 79 edges
7. `SurveyEvent` - 63 edges
8. `SessionScreen()` - 63 edges
9. `Stamp` - 59 edges
10. `NearbyMesh` - 57 edges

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

## Communities (191 total, 99 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.05
Nodes (12): BarItem(), BigTool(), LastDetails, Preset, Tool, ANNOTATION, COMMENT, LINE (+4 more)

### Community 1 - "Community 1"
Cohesion: 0.08
Nodes (22): SessionImporter, CaptationWriter, SessionJournal, SessionReader, Streams, DxfHint, ImuSample, SessionStarted (+14 more)

### Community 2 - "Community 2"
Cohesion: 0.10
Nodes (37): AimCue, CalibMark, ForcibleControlPoint, LiveState, SurveyPositions, Resolved, SessionData, Attachment (+29 more)

### Community 3 - "Community 3"
Cohesion: 0.05
Nodes (6): ExportWorker, SynchroService, SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE

### Community 4 - "Community 4"
Cohesion: 0.05
Nodes (21): arrowIcon(), dashedDot(), dot(), FingerPhase, CANCEL, DOWN, MOVE, UP (+13 more)

### Community 5 - "Community 5"
Cohesion: 0.06
Nodes (10): MainActivity, aimState(), ArControls(), ArLabels(), ArReticle(), HomeScreen(), storageLabel(), TapMode (+2 more)

### Community 6 - "Community 6"
Cohesion: 0.07
Nodes (16): cadastreTileSource(), OnlineTileSourceBase, MapCameraStore, Cam, OfflineZone, Outcome, SiteTileCache, tileSourceFor() (+8 more)

### Community 7 - "Community 7"
Cohesion: 0.15
Nodes (10): Calibrator, Relocalizer, Enu, LocalObservation, ReferencePoint, CalibrationTest, main(), RebootOrderTest (+2 more)

### Community 8 - "Community 8"
Cohesion: 0.13
Nodes (6): SiteTarget, TargetNetwork, TargetNetworks, LegacyTarget, Merge, TargetNetworkTest

### Community 9 - "Community 9"
Cohesion: 0.09
Nodes (20): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+12 more)

### Community 10 - "Community 10"
Cohesion: 0.06
Nodes (20): Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro, LumiTheme() (+12 more)

### Community 11 - "Community 11"
Cohesion: 0.09
Nodes (18): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+10 more)

### Community 12 - "Community 12"
Cohesion: 0.09
Nodes (17): Ids, SitePosition, Fix, LocationListener, NearbyMeshSection(), nearbyPermissions(), nearbyPermissionsGranted(), nearbyRadioPermissions() (+9 more)

### Community 13 - "Community 13"
Cohesion: 0.10
Nodes (10): OsmClient, Fetched, envelope(), setOrigin(), setRect(), setRects(), BBox, OsmSnapshot (+2 more)

### Community 14 - "Community 14"
Cohesion: 0.08
Nodes (15): PositionStatus, Source, AR, GPS, MANUAL, NONE, OsmFeature, OsmSelection (+7 more)

### Community 15 - "Community 15"
Cohesion: 0.14
Nodes (5): CaptationJournalTest, JournalExportTest, JournalSegmentsTest, LongExportMain, SegmentFormatsTest

### Community 16 - "Community 16"
Cohesion: 0.13
Nodes (24): collect(), azimuth_to_rotation(), convergence_deg(), l93_to_lonlat(), lonlat_to_l93(), merge(), Obj, dxf_to_features() (+16 more)

### Community 17 - "Community 17"
Cohesion: 0.13
Nodes (26): apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract(), families_in(), iso_to_s(), main(), _norm() (+18 more)

### Community 19 - "Community 19"
Cohesion: 0.18
Nodes (3): NearbyMesh, SimPeer, UiState

### Community 20 - "Community 20"
Cohesion: 0.12
Nodes (9): PoseGeometry, TrajectoryCorrector, Segment, Summary, ControlPointFeatures, Repere, rd(), Angles (+1 more)

### Community 21 - "Community 21"
Cohesion: 0.13
Nodes (5): V3, ArGeometry, PlaneEq, ArMeasure, ArGeometryTest

### Community 22 - "Community 22"
Cohesion: 0.11
Nodes (6): Frames, GeoJsonFeatures, GeoJsonSeq, GeoJsonSeqWriter, ReadResult, GeoJsonExportTest

### Community 23 - "Community 23"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 24 - "Community 24"
Cohesion: 0.15
Nodes (3): Vec2, PositioningTest, RecalageMultiPointTest

### Community 25 - "Community 25"
Cohesion: 0.12
Nodes (12): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+4 more)

### Community 26 - "Community 26"
Cohesion: 0.13
Nodes (15): apply_validated(), _lonlat(), main(), osm_rings(), _read_pairs(), run(), to_dwg(), write_counts_csv() (+7 more)

### Community 27 - "Community 27"
Cohesion: 0.13
Nodes (8): PlanPlacement, PlanTwoPointCalibration, Outcome, Done, Next, Rejected, PlanPlacementTest, PlanTwoPointCalibrationTest

### Community 28 - "Community 28"
Cohesion: 0.10
Nodes (3): Ndjson, SegmentedAppender, NdjsonAppender

### Community 29 - "Community 29"
Cohesion: 0.18
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 30 - "Community 30"
Cohesion: 0.11
Nodes (17): _add_annotation(), _attr_values(), DxfOptions, DxfStats, _ensure_attdefs(), generate(), _legend(), _remove_geodata() (+9 more)

### Community 31 - "Community 31"
Cohesion: 0.12
Nodes (3): ImuCsv, TimeBase, ExportZipTest

### Community 32 - "Community 32"
Cohesion: 0.17
Nodes (7): Heard, Round, IdFrame, Decoded, MultiChirp, Heard, SyncAcousticTest

### Community 34 - "Community 34"
Cohesion: 0.07
Nodes (8): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark, ArPlaneDiagnose, PlaneDesc, Stats

### Community 35 - "Community 35"
Cohesion: 0.14
Nodes (4): AprilTagDetector, Detection, Gray, AprilTagRealImagesTest

### Community 36 - "Community 36"
Cohesion: 0.12
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 37 - "Community 37"
Cohesion: 0.20
Nodes (4): Repository, ExportResult, ReimportResult, Site

### Community 38 - "Community 38"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 39 - "Community 39"
Cohesion: 0.18
Nodes (7): CrsInfo, LatLon, LocalTangentPlane, Wgs84, Ecef, Fixtures, GeoTest

### Community 40 - "Community 40"
Cohesion: 0.14
Nodes (5): CorrectedPoint, MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 41 - "Community 41"
Cohesion: 0.14
Nodes (11): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, FormatVersions, hex(), LoadedExport, SessionExporter (+3 more)

### Community 44 - "Community 44"
Cohesion: 0.18
Nodes (12): DrawPanel(), DrawState, EditPanel, EDIT, MOVE, SelectedShape(), SelectedShapeBar(), ShapeMover() (+4 more)

### Community 45 - "Community 45"
Cohesion: 0.11
Nodes (5): drawLsGlyph(), LsSymbol(), lsSymbolDrawable(), pathOf(), ToolIcons

### Community 46 - "Community 46"
Cohesion: 0.18
Nodes (5): downloadZone(), TileCachePolicy, TileMath, ZoneDownload, BasemapsTest

### Community 47 - "Community 47"
Cohesion: 0.13
Nodes (13): SynchroPeerCard(), SyncDisplay, Banner, Level, ERROR, OK, WAIT, Link (+5 more)

### Community 48 - "Community 48"
Cohesion: 0.10
Nodes (3): BoundedApproximater, MapPrefs, SiteTileProvider

### Community 49 - "Community 49"
Cohesion: 0.11
Nodes (13): SiteRects, Handle, E, MOVE, N, NE, NW, S (+5 more)

### Community 50 - "Community 50"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 51 - "Community 51"
Cohesion: 0.19
Nodes (3): LsCatalog, LsItem, LsText

### Community 52 - "Community 52"
Cohesion: 0.18
Nodes (7): PlanarPose, Choice, Intrinsics, Pose, Sheet, TagTargets, Reading

### Community 53 - "Community 53"
Cohesion: 0.17
Nodes (7): Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 54 - "Community 54"
Cohesion: 0.12
Nodes (4): GpsRecorder, SensorRecorder, SensorEventListener, StampFactory

### Community 55 - "Community 55"
Cohesion: 0.20
Nodes (3): AddressHistory, SavedAddress, AddressHistoryTest

### Community 56 - "Community 56"
Cohesion: 0.18
Nodes (4): shapeLines(), ShapeEvent, Shapes, ShapesDetailsTest

### Community 57 - "Community 57"
Cohesion: 0.15
Nodes (8): LsPrim, Arc, Circle, Line, Poly, Rect, LsSymbols, LsSymbolsTest

### Community 58 - "Community 58"
Cohesion: 0.19
Nodes (7): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents, Similarity2D

### Community 59 - "Community 59"
Cohesion: 0.19
Nodes (6): SupportFromTilt, Support, MUR, PLAFOND, SOL, SupportFromTiltTest

### Community 60 - "Community 60"
Cohesion: 0.14
Nodes (9): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+1 more)

### Community 62 - "Community 62"
Cohesion: 0.20
Nodes (10): SyncMethod, AUDIO_CHIRP, MANUAL_TAP, Chirp, ChirpDetection, ChirpDetector, DeviceSyncLog, SyncEstimator (+2 more)

### Community 63 - "Community 63"
Cohesion: 0.20
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 64 - "Community 64"
Cohesion: 0.20
Nodes (5): HeardChirp, SensorInventory, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 66 - "Community 66"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 67 - "Community 67"
Cohesion: 0.16
Nodes (9): CalibrationSolver, GnssClassifier, GnssObservation, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds (+1 more)

### Community 68 - "Community 68"
Cohesion: 0.13
Nodes (7): Tag36h11, rotX(), rotY(), rotZ(), shade(), Sheet, sheet()

### Community 69 - "Community 69"
Cohesion: 0.22
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 70 - "Community 70"
Cohesion: 0.18
Nodes (3): LsCatalogException, LsRecents, LsCatalogTest

### Community 71 - "Community 71"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 72 - "Community 72"
Cohesion: 0.18
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 73 - "Community 73"
Cohesion: 0.29
Nodes (16): MeshMsg, ClockInfo, Hello, Media, Ping, Pong, Sensors, StartCapture (+8 more)

### Community 74 - "Community 74"
Cohesion: 0.18
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 76 - "Community 76"
Cohesion: 0.15
Nodes (12): Capture, CAPTURING, IDLE, STOPPED, Clock, ALIGNED, ALIGNING, NOT_ALIGNED (+4 more)

### Community 77 - "Community 77"
Cohesion: 0.18
Nodes (4): Clock, TimeMath, TimeTest, Clock

### Community 79 - "Community 79"
Cohesion: 0.27
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 80 - "Community 80"
Cohesion: 0.28
Nodes (4): ControlPointCheck, Refusal, ControlPoint, FieldAnomaliesTest

### Community 82 - "Community 82"
Cohesion: 0.25
Nodes (4): MasterMesh, MeshLog, SyncMeshScreenTest, SyncMeshTest

### Community 83 - "Community 83"
Cohesion: 0.18
Nodes (5): decodeCodes(), encodeCodes(), LsCatalogPicker(), LsQuickStore, persistedCodes()

### Community 84 - "Community 84"
Cohesion: 0.23
Nodes (7): CatalogEntry, EquipmentCatalog, LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED

### Community 86 - "Community 86"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 89 - "Community 89"
Cohesion: 0.26
Nodes (4): TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest

### Community 90 - "Community 90"
Cohesion: 0.24
Nodes (3): DragMove, ScreenProjection, DragMoveTest

### Community 91 - "Community 91"
Cohesion: 0.25
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 94 - "Community 94"
Cohesion: 0.29
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 100 - "Community 100"
Cohesion: 0.31
Nodes (3): BootInfo, DeviceName, SettingsScreen()

### Community 105 - "Community 105"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 108 - "Community 108"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 109 - "Community 109"
Cohesion: 0.22
Nodes (9): publier_sans_maestro, on, push, workflow_dispatch, default, description, type, branches (+1 more)

### Community 110 - "Community 110"
Cohesion: 0.39
Nodes (5): MenuBox(), MenuItem(), ObjectMapMenu(), QuickAddMenu(), ShapeTextDialog()

### Community 111 - "Community 111"
Cohesion: 0.25
Nodes (8): Mode, CALIBRATE, DRAW, EXPORT, NONE, RELOCALIZE, SURVEY, SYNC

### Community 115 - "Community 115"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 116 - "Community 116"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 120 - "Community 120"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 124 - "Community 124"
Cohesion: 0.40
Nodes (4): SyncRole2, CAPTATION_ESCLAVE, SAISIE_MAITRE, Notice

### Community 129 - "Community 129"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

## Knowledge Gaps
- **151 isolated node(s):** `Home`, `NewSite`, `Settings`, `Synchro`, `AboveFloor` (+146 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 634 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **99 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Enu` connect `Community 7` to `Community 0`, `Community 1`, `Community 2`, `Community 9`, `Community 14`, `Community 15`, `Community 20`, `Community 22`, `Community 23`, `Community 25`, `Community 27`, `Community 29`, `Community 31`, `Community 33`, `Community 39`, `Community 40`, `Community 41`, `Community 42`, `Community 44`, `Community 56`, `Community 58`, `Community 61`, `Community 65`, `Community 68`, `Community 75`, `Community 81`, `Community 88`, `Community 90`, `Community 95`, `Community 96`, `Community 114`?**
  _High betweenness centrality (0.096) - this node is a cross-community bridge._
- **What connects `Home`, `NewSite`, `Settings` to the rest of the system?**
  _151 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.04792792792792793 - nodes in this community are weakly interconnected._
- **Why does `LatLon` connect `Community 39` to `Community 0`, `Community 1`, `Community 2`, `Community 4`, `Community 5`, `Community 7`, `Community 9`, `Community 12`, `Community 13`, `Community 14`, `Community 33`, `Community 37`, `Community 40`, `Community 44`, `Community 46`, `Community 49`, `Community 53`, `Community 55`, `Community 58`, `Community 61`, `Community 65`, `Community 68`, `Community 87`, `Community 90`, `Community 94`?**
  _High betweenness centrality (0.073) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.08333333333333333 - nodes in this community are weakly interconnected._
- **Why does `V3` connect `Community 21` to `Community 96`, `Community 65`, `Community 34`, `Community 2`, `Community 68`, `Community 5`, `Community 1`, `Community 71`, `Community 33`, `Community 7`, `Community 74`, `Community 50`, `Community 52`, `Community 85`, `Community 25`, `Community 58`, `Community 59`, `Community 61`?**
  _High betweenness centrality (0.065) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.10291858678955453 - nodes in this community are weakly interconnected._