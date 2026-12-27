# Graph Report - eclairage  (2026-12-27)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3548 nodes · 10443 edges · 198 communities (101 shown, 97 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 121 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `77770f5c`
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
- Community 182
- Community 183
- Community 184
- Community 185
- Community 186
- Community 187
- Community 188

## God Nodes (most connected - your core abstractions)
1. `Enu` - 169 edges
2. `V3` - 130 edges
3. `Vec2` - 119 edges
4. `SessionEvent` - 98 edges
5. `LatLon` - 90 edges
6. `BBox` - 86 edges
7. `SurveyEvent` - 69 edges
8. `SessionScreen()` - 63 edges
9. `Stamp` - 61 edges
10. `NearbyMesh` - 58 edges

## Surprising Connections (you probably didn't know these)
- `Fix` --references--> `LatLon`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Platform.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `OsmMap()` --calls--> `LocalTangentPlane`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/ui/MapView.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `ControlRow` --references--> `ControlPointEvent`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `Heard` --references--> `AudioDetection`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/capture/AudioSync.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `Round` --calls--> `AudioDetection`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/capture/AudioSync.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt

## Import Cycles
- None detected.

## Communities (198 total, 97 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.06
Nodes (22): DrawPanel(), DrawState, EditPanel, EDIT, MOVE, SelectedShape(), SelectedShapeBar(), shapeLines() (+14 more)

### Community 1 - "Community 1"
Cohesion: 0.06
Nodes (13): ArMeasure, ControlPointFeatures, Repere, rd(), SessionImporter, Frames, GeoJsonSeq, Releves (+5 more)

### Community 2 - "Community 2"
Cohesion: 0.08
Nodes (47): AimCue, CalibMark, ForcibleControlPoint, LiveState, CorrectedPoint, Relocalizer, CrsInfo, AudioDetection (+39 more)

### Community 3 - "Community 3"
Cohesion: 0.09
Nodes (13): SessionJournal, SessionReader, Streams, ImuSample, CaptationJournalTest, Format01CompatTest, JournalExportTest, JournalSegmentsTest (+5 more)

### Community 4 - "Community 4"
Cohesion: 0.07
Nodes (19): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+11 more)

### Community 5 - "Community 5"
Cohesion: 0.11
Nodes (7): Calibrator, Angles, ControlPointEvent, LocalObservation, ReferencePoint, CalibrationTexts, ResumeSessionTest

### Community 6 - "Community 6"
Cohesion: 0.07
Nodes (9): aimState(), ArControls(), ArLabels(), ArReticle(), MenuBox(), MenuItem(), ObjectMapMenu(), QuickAddMenu() (+1 more)

### Community 7 - "Community 7"
Cohesion: 0.09
Nodes (29): collect(), _lonlat(), osm_rings(), run(), azimuth_to_rotation(), convergence_deg(), fit_similarity(), l93_to_lonlat() (+21 more)

### Community 8 - "Community 8"
Cohesion: 0.06
Nodes (17): BarItem(), BigTool(), LastDetails, Preset, Tool, ANNOTATION, COMMENT, LINE (+9 more)

### Community 9 - "Community 9"
Cohesion: 0.07
Nodes (19): Counts, Level, Room, PointNumbers, Parsed, SerialPlacement, Draft, Reason (+11 more)

### Community 10 - "Community 10"
Cohesion: 0.09
Nodes (21): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+13 more)

### Community 11 - "Community 11"
Cohesion: 0.10
Nodes (12): Heard, Round, ChirpDetection, DeviceSyncLog, IdFrame, Decoded, MultiChirp, Heard (+4 more)

### Community 12 - "Community 12"
Cohesion: 0.08
Nodes (16): cadastreTileSource(), OnlineTileSourceBase, MapCameraStore, Cam, MapPrefs, OfflineZone, Outcome, SiteTileCache (+8 more)

### Community 13 - "Community 13"
Cohesion: 0.13
Nodes (36): exif_time(), _ifd(), read_exif(), _ascii(), _ifd(), iso(), jpeg(), _jpeg() (+28 more)

### Community 14 - "Community 14"
Cohesion: 0.06
Nodes (13): MainActivity, Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro (+5 more)

### Community 15 - "Community 15"
Cohesion: 0.09
Nodes (18): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+10 more)

### Community 16 - "Community 16"
Cohesion: 0.05
Nodes (4): LayerGroup, MapArrow, MapLayers, MapListener

### Community 17 - "Community 17"
Cohesion: 0.11
Nodes (30): apply_validated(), _decide(), own(), score_photo(), apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract() (+22 more)

### Community 18 - "Community 18"
Cohesion: 0.10
Nodes (5): GeoJsonFeatures, GeoJsonSeqWriter, Captation, CaptationWriter, GeoJsonExportTest

### Community 19 - "Community 19"
Cohesion: 0.09
Nodes (6): GnssClassifier, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds

### Community 20 - "Community 20"
Cohesion: 0.18
Nodes (3): NearbyMesh, SimPeer, UiState

### Community 21 - "Community 21"
Cohesion: 0.15
Nodes (8): PoseGeometry, TrajectoryCorrector, Segment, Summary, SurveyPositions, Resolved, PoseSample, SurveyPositionsTest

### Community 22 - "Community 22"
Cohesion: 0.14
Nodes (4): Enu, Zones, ZoneEventTest, ZonesTest

### Community 23 - "Community 23"
Cohesion: 0.17
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 24 - "Community 24"
Cohesion: 0.08
Nodes (10): BootInfo, DeviceName, Ids, SitePosition, Fix, LocationListener, SettingsScreen(), nearbyPermissions() (+2 more)

### Community 25 - "Community 25"
Cohesion: 0.14
Nodes (11): downloadZone(), envelope(), setOrigin(), setRect(), setRects(), TileCachePolicy, TileMath, ZoneDownload (+3 more)

### Community 26 - "Community 26"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 27 - "Community 27"
Cohesion: 0.10
Nodes (6): ImuCsv, Writer, InventoryCsv, Photo, Row, InventoryCsvTest

### Community 29 - "Community 29"
Cohesion: 0.10
Nodes (10): MapContent, MapLine, MapPoint, MapEventsReceiver, LatLon, Wgs84, Ecef, DragMove (+2 more)

### Community 30 - "Community 30"
Cohesion: 0.12
Nodes (19): main(), _read_pairs(), _add_annotation(), _attr_values(), DxfOptions, DxfStats, _ensure_attdefs(), generate() (+11 more)

### Community 31 - "Community 31"
Cohesion: 0.12
Nodes (12): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+4 more)

### Community 32 - "Community 32"
Cohesion: 0.12
Nodes (12): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents, PoseJumpPolicy, Action (+4 more)

### Community 33 - "Community 33"
Cohesion: 0.17
Nodes (4): Repository, ExportResult, ReimportResult, Site

### Community 34 - "Community 34"
Cohesion: 0.11
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 35 - "Community 35"
Cohesion: 0.12
Nodes (16): photo_hyperlinks(), to_dwg(), apply_clocks(), apply_decisions(), _file_ref(), link(), links_for_dxf(), load_session() (+8 more)

### Community 36 - "Community 36"
Cohesion: 0.13
Nodes (13): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, FormatVersions, hex(), LoadedExport, SessionExporter (+5 more)

### Community 37 - "Community 37"
Cohesion: 0.07
Nodes (3): DeviceInfo, EndpointDiscoveryCallback, VisitEnd

### Community 38 - "Community 38"
Cohesion: 0.12
Nodes (3): OsmClient, Fetched, OsmSnapshot

### Community 39 - "Community 39"
Cohesion: 0.12
Nodes (9): OsmFeature, OsmSelection, Footprint, Sketch, PolygonTap, ADD, CLOSE, IGNORE (+1 more)

### Community 40 - "Community 40"
Cohesion: 0.13
Nodes (5): FrameYaw, Sample, FrameYawWindow, GyroHeading, FrameYawTest

### Community 41 - "Community 41"
Cohesion: 0.14
Nodes (4): AprilTagDetector, Detection, Gray, AprilTagRealImagesTest

### Community 42 - "Community 42"
Cohesion: 0.13
Nodes (9): V3, Tag36h11, rotX(), rotY(), rotZ(), shade(), Sheet, sheet() (+1 more)

### Community 43 - "Community 43"
Cohesion: 0.18
Nodes (3): CalibrationTest, RebootOrderTest, ResumableExportTest

### Community 44 - "Community 44"
Cohesion: 0.10
Nodes (5): HomeScreen(), storageLabel(), TapMode, ORIGIN, RECT

### Community 45 - "Community 45"
Cohesion: 0.16
Nodes (3): ArGeometry, PlaneEq, ArGeometryTest

### Community 46 - "Community 46"
Cohesion: 0.11
Nodes (13): SiteRects, Handle, E, MOVE, N, NE, NW, S (+5 more)

### Community 48 - "Community 48"
Cohesion: 0.13
Nodes (13): SynchroBanner(), SyncDisplay, Banner, Level, ERROR, OK, WAIT, Link (+5 more)

### Community 49 - "Community 49"
Cohesion: 0.18
Nodes (5): ControlPointCheck, Refusal, ControlPoint, ControlPointMismatchTest, FieldAnomaliesTest

### Community 50 - "Community 50"
Cohesion: 0.16
Nodes (8): OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 51 - "Community 51"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 52 - "Community 52"
Cohesion: 0.08
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 53 - "Community 53"
Cohesion: 0.16
Nodes (5): JumpWatch, Suspect, PoseJump, JumpWatchTest, PoseJumpTest

### Community 54 - "Community 54"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 55 - "Community 55"
Cohesion: 0.21
Nodes (3): Vec2, GnssObservation, PositioningTest

### Community 56 - "Community 56"
Cohesion: 0.15
Nodes (4): MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 58 - "Community 58"
Cohesion: 0.19
Nodes (3): LsCatalog, LsItem, LsText

### Community 59 - "Community 59"
Cohesion: 0.18
Nodes (7): PlanarPose, Choice, Intrinsics, Pose, Sheet, TagTargets, Reading

### Community 60 - "Community 60"
Cohesion: 0.19
Nodes (6): SupportFromTilt, Support, MUR, PLAFOND, SOL, SupportFromTiltTest

### Community 62 - "Community 62"
Cohesion: 0.12
Nodes (4): GpsRecorder, SensorRecorder, SensorEventListener, StampFactory

### Community 64 - "Community 64"
Cohesion: 0.12
Nodes (3): drawLsGlyph(), LsSymbol(), ToolIcons

### Community 65 - "Community 65"
Cohesion: 0.19
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 67 - "Community 67"
Cohesion: 0.18
Nodes (13): SyncEvent, SyncMethod, AUDIO_CHIRP, MANUAL_TAP, SyncRole, EMITTER, PARTICIPANT, RECEIVER (+5 more)

### Community 68 - "Community 68"
Cohesion: 0.19
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 69 - "Community 69"
Cohesion: 0.20
Nodes (3): AddressHistory, SavedAddress, AddressHistoryTest

### Community 70 - "Community 70"
Cohesion: 0.14
Nodes (9): SyncRole2, CAPTATION_ESCLAVE, SAISIE_MAITRE, SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE, Notice (+1 more)

### Community 71 - "Community 71"
Cohesion: 0.14
Nodes (11): arrowIcon(), dashedDot(), dot(), Gesture, gp(), MapAnchored, noteIcon(), OsmMap() (+3 more)

### Community 72 - "Community 72"
Cohesion: 0.25
Nodes (18): MeshMsg, ClockInfo, Hello, Media, Ping, Pong, Sensors, SiteShare (+10 more)

### Community 73 - "Community 73"
Cohesion: 0.15
Nodes (8): CatalogEntry, EquipmentCatalog, LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED, SurveyEdits

### Community 75 - "Community 75"
Cohesion: 0.20
Nodes (8): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, MasterMesh, MeshLog, SyncMeshScreenTest, SyncMeshTest

### Community 76 - "Community 76"
Cohesion: 0.20
Nodes (4): TargetNetwork, TargetNetworks, LegacyTarget, Merge

### Community 77 - "Community 77"
Cohesion: 0.16
Nodes (10): lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line, Poly, Rect (+2 more)

### Community 78 - "Community 78"
Cohesion: 0.22
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 79 - "Community 79"
Cohesion: 0.14
Nodes (5): AndroidClock, Clock, TimeMath, TimeTest, Clock

### Community 80 - "Community 80"
Cohesion: 0.18
Nodes (3): LsCatalogException, LsRecents, LsCatalogTest

### Community 81 - "Community 81"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 83 - "Community 83"
Cohesion: 0.21
Nodes (3): CalibrationSolver, SolverSettings, RecalageMultiPointTest

### Community 84 - "Community 84"
Cohesion: 0.24
Nodes (8): alias_map(), _find_root(), load_package(), normalise(), Package, read_geojsonl(), sha256(), _root_dir()

### Community 87 - "Community 87"
Cohesion: 0.24
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 88 - "Community 88"
Cohesion: 0.19
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 91 - "Community 91"
Cohesion: 0.21
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 92 - "Community 92"
Cohesion: 0.18
Nodes (9): Capture, CAPTURING, IDLE, STOPPED, ClockAlign, ClockSample, Frame, NOT_SHARED (+1 more)

### Community 94 - "Community 94"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 95 - "Community 95"
Cohesion: 0.29
Nodes (9): rememberMeshNowNs(), SynchroJournal(), SynchroPeerCard(), MasterPanel(), Prerequisites(), SceneActive(), SlavePanel(), SynchroExportBar() (+1 more)

### Community 97 - "Community 97"
Cohesion: 0.27
Nodes (5): TargetAdjust, Obs, Prior, Result, TargetAdjustTest

### Community 98 - "Community 98"
Cohesion: 0.29
Nodes (4): TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest

### Community 99 - "Community 99"
Cohesion: 0.31
Nodes (4): HeardChirp, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 100 - "Community 100"
Cohesion: 0.25
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 101 - "Community 101"
Cohesion: 0.29
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 104 - "Community 104"
Cohesion: 0.29
Nodes (4): ArPlaneDiagnose, PlaneDesc, Stats, ArPlaneDiagnoseTest

### Community 113 - "Community 113"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 115 - "Community 115"
Cohesion: 0.36
Nodes (3): siteZoom(), ScaleZoom, ScaleZoomTest

### Community 116 - "Community 116"
Cohesion: 0.22
Nodes (6): PositionStatus, Source, AR, GPS, MANUAL, NONE

### Community 119 - "Community 119"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 120 - "Community 120"
Cohesion: 0.22
Nodes (9): publier_sans_maestro, on, push, workflow_dispatch, default, description, type, branches (+1 more)

### Community 122 - "Community 122"
Cohesion: 0.25
Nodes (8): Mode, CALIBRATE, DRAW, EXPORT, NONE, RELOCALIZE, SURVEY, SYNC

### Community 124 - "Community 124"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 125 - "Community 125"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 130 - "Community 130"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 132 - "Community 132"
Cohesion: 0.33
Nodes (5): MapFilters, MapTone, DARK, NORMAL, RED

### Community 133 - "Community 133"
Cohesion: 0.40
Nodes (4): ThemeMode, DAY, NIGHT, NIGHT_RED

### Community 136 - "Community 136"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

## Knowledge Gaps
- **157 isolated node(s):** `Home`, `NewSite`, `Settings`, `Synchro`, `AboveFloor` (+152 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 670 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **97 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Enu` connect `Community 22` to `Community 0`, `Community 1`, `Community 2`, `Community 3`, `Community 4`, `Community 5`, `Community 8`, `Community 10`, `Community 16`, `Community 18`, `Community 19`, `Community 21`, `Community 23`, `Community 26`, `Community 29`, `Community 31`, `Community 32`, `Community 36`, `Community 39`, `Community 42`, `Community 43`, `Community 56`, `Community 66`, `Community 74`, `Community 90`, `Community 110`, `Community 118`?**
  _High betweenness centrality (0.073) - this node is a cross-community bridge._
- **What connects `Home`, `NewSite`, `Settings` to the rest of the system?**
  _157 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.058276333789329685 - nodes in this community are weakly interconnected._
- **Why does `LatLon` connect `Community 29` to `Community 1`, `Community 2`, `Community 129`, `Community 5`, `Community 10`, `Community 16`, `Community 19`, `Community 22`, `Community 24`, `Community 25`, `Community 32`, `Community 33`, `Community 38`, `Community 39`, `Community 44`, `Community 46`, `Community 50`, `Community 71`, `Community 101`, `Community 107`, `Community 108`, `Community 110`?**
  _High betweenness centrality (0.070) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.05574229691876751 - nodes in this community are weakly interconnected._
- **Why does `BBox` connect `Community 25` to `Community 1`, `Community 2`, `Community 129`, `Community 5`, `Community 134`, `Community 12`, `Community 16`, `Community 19`, `Community 29`, `Community 32`, `Community 33`, `Community 38`, `Community 39`, `Community 44`, `Community 46`, `Community 50`, `Community 57`, `Community 71`, `Community 87`, `Community 101`, `Community 107`, `Community 108`?**
  _High betweenness centrality (0.063) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.07669703203056127 - nodes in this community are weakly interconnected._