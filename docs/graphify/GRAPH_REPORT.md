# Graph Report - eclairage  (2026-12-21)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3469 nodes · 10224 edges · 196 communities (100 shown, 96 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 114 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `2d01c381`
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
- Community 130
- Community 131
- Community 133
- Community 134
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
- Community 182
- Community 183
- Community 184
- Community 185
- Community 186

## God Nodes (most connected - your core abstractions)
1. `Enu` - 168 edges
2. `V3` - 130 edges
3. `Vec2` - 119 edges
4. `SessionEvent` - 95 edges
5. `LatLon` - 90 edges
6. `BBox` - 86 edges
7. `SurveyEvent` - 66 edges
8. `SessionScreen()` - 63 edges
9. `Stamp` - 61 edges
10. `NearbyMesh` - 58 edges

## Surprising Connections (you probably didn't know these)
- `Fix` --references--> `LatLon`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Platform.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `CalibMark` --references--> `Enu`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `ForcibleControlPoint` --references--> `PoseSample`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `ForcibleControlPoint` --references--> `ControlPointCheck`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/position/CalibrationChecks.kt
- `LiveState` --references--> `CorrectedPoint`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/compute/Compute.kt

## Import Cycles
- None detected.

## Communities (196 total, 96 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.08
Nodes (55): AimCue, CalibMark, ForcibleControlPoint, LiveState, Calibrator, Relocalizer, AudioDetection, CalibrationEvent (+47 more)

### Community 1 - "Community 1"
Cohesion: 0.05
Nodes (5): HomeScreen(), storageLabel(), TapMode, ORIGIN, RECT

### Community 2 - "Community 2"
Cohesion: 0.09
Nodes (10): SessionJournal, SessionReader, ImuSample, CaptationJournalTest, ExportZipTest, JournalExportTest, JournalSegmentsTest, SegmentFormatsTest (+2 more)

### Community 3 - "Community 3"
Cohesion: 0.08
Nodes (7): Frames, GeoJsonFeatures, GeoJsonSeq, LocalTangentPlane, Streams, Details, ShapesDetailsTest

### Community 4 - "Community 4"
Cohesion: 0.08
Nodes (16): Heard, Round, VoiceRecorder, Chirp, ChirpDetection, ChirpDetector, DeviceSyncLog, IdFrame (+8 more)

### Community 5 - "Community 5"
Cohesion: 0.05
Nodes (21): arrowIcon(), dashedDot(), dot(), FingerPhase, CANCEL, DOWN, MOVE, UP (+13 more)

### Community 6 - "Community 6"
Cohesion: 0.07
Nodes (17): cadastreTileSource(), OnlineTileSourceBase, MapCameraStore, Cam, MapPrefs, OfflineZone, Outcome, SiteTileCache (+9 more)

### Community 7 - "Community 7"
Cohesion: 0.06
Nodes (8): ExportJobs, SynchroService, SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE, Notice, SyncServiceTest

### Community 8 - "Community 8"
Cohesion: 0.08
Nodes (22): BarItem(), BigTool(), DrawPanel(), DrawState, EditPanel, EDIT, MOVE, LastDetails (+14 more)

### Community 9 - "Community 9"
Cohesion: 0.11
Nodes (7): shapeLines(), ShapeMover(), Enu, ShapeEvent, Shapes, Zones, ZoneEventTest

### Community 10 - "Community 10"
Cohesion: 0.13
Nodes (6): SiteTarget, TargetNetwork, TargetNetworks, LegacyTarget, Merge, TargetNetworkTest

### Community 11 - "Community 11"
Cohesion: 0.09
Nodes (20): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+12 more)

### Community 12 - "Community 12"
Cohesion: 0.10
Nodes (29): apply_validated(), collect(), _lonlat(), main(), osm_rings(), photo_hyperlinks(), _read_pairs(), run() (+21 more)

### Community 13 - "Community 13"
Cohesion: 0.14
Nodes (5): NearbyMesh, LastRound, SimPeer, SlaveRecorder, UiState

### Community 14 - "Community 14"
Cohesion: 0.09
Nodes (16): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, FormatVersions, hex(), LoadedExport, SessionExporter (+8 more)

### Community 15 - "Community 15"
Cohesion: 0.11
Nodes (26): l93_to_lonlat(), alias_map(), load_package(), normalise(), read_geojsonl(), sha256(), extract(), dxf_to_features() (+18 more)

### Community 16 - "Community 16"
Cohesion: 0.09
Nodes (18): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+10 more)

### Community 18 - "Community 18"
Cohesion: 0.14
Nodes (35): exif_time(), validation_proposals(), _ascii(), _ifd(), iso(), jpeg(), _jpeg(), jpeg_without_exif() (+27 more)

### Community 19 - "Community 19"
Cohesion: 0.08
Nodes (5): Captation, CaptationWriter, SegmentedAppender, NdjsonAppender, ReadResult

### Community 20 - "Community 20"
Cohesion: 0.06
Nodes (3): EndpointDiscoveryCallback, SensorEventListener, VisitEnd

### Community 21 - "Community 21"
Cohesion: 0.07
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 22 - "Community 22"
Cohesion: 0.15
Nodes (8): PoseGeometry, TrajectoryCorrector, Segment, Summary, SurveyPositions, Resolved, PoseSample, SurveyPositionsTest

### Community 23 - "Community 23"
Cohesion: 0.17
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 24 - "Community 24"
Cohesion: 0.12
Nodes (24): _decide(), score_photo(), apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), families_in(), iso_to_s(), main() (+16 more)

### Community 25 - "Community 25"
Cohesion: 0.13
Nodes (5): V3, ArGeometry, PlaneEq, ArMeasure, ArGeometryTest

### Community 26 - "Community 26"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 27 - "Community 27"
Cohesion: 0.13
Nodes (3): SynchroArchive, SynchroHeader, SynchroArchiveTest

### Community 28 - "Community 28"
Cohesion: 0.12
Nodes (12): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+4 more)

### Community 29 - "Community 29"
Cohesion: 0.12
Nodes (5): FrameYaw, Sample, FrameYawWindow, GyroHeading, FrameYawTest

### Community 30 - "Community 30"
Cohesion: 0.08
Nodes (13): LumiTheme(), MapFilters, MapTone, DARK, NORMAL, RED, themeBackground(), ThemeMode (+5 more)

### Community 31 - "Community 31"
Cohesion: 0.11
Nodes (9): SensorRecorder, CrsInfo, Device, SessionHeader, StampFactory, TimeBase, TimeMath, Fixtures (+1 more)

### Community 32 - "Community 32"
Cohesion: 0.14
Nodes (9): OsmClient, Fetched, envelope(), setOrigin(), setRect(), setRects(), BBox, OsmSnapshot (+1 more)

### Community 33 - "Community 33"
Cohesion: 0.12
Nodes (17): _find_root(), apply_clocks(), apply_decisions(), _file_ref(), _ifd(), link(), own(), load_session() (+9 more)

### Community 34 - "Community 34"
Cohesion: 0.11
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 36 - "Community 36"
Cohesion: 0.14
Nodes (8): PlanPlacement, PlanTwoPointCalibration, Outcome, Done, Next, Rejected, PlanPlacementTest, PlanTwoPointCalibrationTest

### Community 38 - "Community 38"
Cohesion: 0.12
Nodes (9): OsmFeature, OsmSelection, Footprint, Sketch, PolygonTap, ADD, CLOSE, IGNORE (+1 more)

### Community 39 - "Community 39"
Cohesion: 0.14
Nodes (4): AprilTagDetector, Detection, Gray, AprilTagRealImagesTest

### Community 40 - "Community 40"
Cohesion: 0.11
Nodes (11): lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line, Poly, Rect (+3 more)

### Community 41 - "Community 41"
Cohesion: 0.15
Nodes (6): ControlPointCheck, Refusal, CalibrationSolver, ControlPoint, FieldAnomaliesTest, RecalageMultiPointTest

### Community 42 - "Community 42"
Cohesion: 0.11
Nodes (16): SyncDisplay, Banner, Level, ERROR, OK, WAIT, Capture, CAPTURING (+8 more)

### Community 43 - "Community 43"
Cohesion: 0.19
Nodes (3): CalibrationTest, RebootOrderTest, ResumableExportTest

### Community 44 - "Community 44"
Cohesion: 0.15
Nodes (5): CorrectedPoint, MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 45 - "Community 45"
Cohesion: 0.10
Nodes (13): SiteRects, Handle, E, MOVE, N, NE, NW, S (+5 more)

### Community 48 - "Community 48"
Cohesion: 0.22
Nodes (4): Repository, ExportResult, ReimportResult, Site

### Community 49 - "Community 49"
Cohesion: 0.16
Nodes (4): LsCatalog, LsCatalogException, LsItem, LsText

### Community 50 - "Community 50"
Cohesion: 0.19
Nodes (21): Frame, NOT_SHARED, MeshMsg, ClockInfo, Hello, Media, Ping, Pong (+13 more)

### Community 51 - "Community 51"
Cohesion: 0.15
Nodes (10): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, ClockAlign, ClockSample, MasterMesh, MeshLog (+2 more)

### Community 52 - "Community 52"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 54 - "Community 54"
Cohesion: 0.16
Nodes (5): JumpWatch, Suspect, PoseJump, JumpWatchTest, PoseJumpTest

### Community 55 - "Community 55"
Cohesion: 0.11
Nodes (3): BoundedApproximater, SiteTileProvider, TileCachePolicy

### Community 56 - "Community 56"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 57 - "Community 57"
Cohesion: 0.16
Nodes (18): SitePosition, Fix, NearbyMeshSection(), nearbyPermissions(), nearbyPermissionsGranted(), nearbyRadioPermissions(), SynchroBanner(), SynchroJournal() (+10 more)

### Community 59 - "Community 59"
Cohesion: 0.18
Nodes (6): SupportFromTilt, Support, MUR, PLAFOND, SOL, SupportFromTiltTest

### Community 60 - "Community 60"
Cohesion: 0.18
Nodes (7): PlanarPose, Choice, Intrinsics, Pose, Sheet, TagTargets, Reading

### Community 61 - "Community 61"
Cohesion: 0.21
Nodes (4): downloadZone(), TileMath, ZoneDownload, BasemapsTest

### Community 62 - "Community 62"
Cohesion: 0.15
Nodes (3): DragMove, ScreenProjection, DragMoveTest

### Community 63 - "Community 63"
Cohesion: 0.19
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 64 - "Community 64"
Cohesion: 0.12
Nodes (3): drawLsGlyph(), LsSymbol(), ToolIcons

### Community 66 - "Community 66"
Cohesion: 0.15
Nodes (13): OsmElements, OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmMember (+5 more)

### Community 67 - "Community 67"
Cohesion: 0.15
Nodes (9): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+1 more)

### Community 68 - "Community 68"
Cohesion: 0.21
Nodes (3): AddressHistory, SavedAddress, AddressHistoryTest

### Community 69 - "Community 69"
Cohesion: 0.20
Nodes (7): MapContent, MapLine, MapPoint, LatLon, Wgs84, Ecef, GeoTest

### Community 71 - "Community 71"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 72 - "Community 72"
Cohesion: 0.24
Nodes (3): CatalogStore, CatalogEntry, EquipmentCatalog

### Community 73 - "Community 73"
Cohesion: 0.11
Nodes (5): AndroidClock, LocationListener, rememberMeshNowNs(), Clock, Clock

### Community 74 - "Community 74"
Cohesion: 0.13
Nodes (7): azimuth_to_rotation(), convergence_deg(), fit_similarity(), local_to_lonlat(), Similarity, test_azimuth_reference_on_a_meridian(), test_convergence_and_rotation()

### Community 75 - "Community 75"
Cohesion: 0.22
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 76 - "Community 76"
Cohesion: 0.24
Nodes (7): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents, Similarity2D

### Community 77 - "Community 77"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 78 - "Community 78"
Cohesion: 0.18
Nodes (6): LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED, CatalogTest

### Community 80 - "Community 80"
Cohesion: 0.19
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 81 - "Community 81"
Cohesion: 0.20
Nodes (5): ControlPointFeatures, Repere, rd(), Releves, Angles

### Community 82 - "Community 82"
Cohesion: 0.27
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 84 - "Community 84"
Cohesion: 0.19
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 86 - "Community 86"
Cohesion: 0.21
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 87 - "Community 87"
Cohesion: 0.22
Nodes (5): PoseJumpPolicy, Action, CARRY, FLAG_ONLY, PoseJumpPolicyTest

### Community 91 - "Community 91"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 93 - "Community 93"
Cohesion: 0.25
Nodes (4): BootInfo, DeviceInfo, DeviceName, SettingsScreen()

### Community 95 - "Community 95"
Cohesion: 0.27
Nodes (5): TargetAdjust, Obs, Prior, Result, TargetAdjustTest

### Community 96 - "Community 96"
Cohesion: 0.26
Nodes (4): TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest

### Community 97 - "Community 97"
Cohesion: 0.31
Nodes (4): HeardChirp, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 99 - "Community 99"
Cohesion: 0.22
Nodes (5): decodeCodes(), encodeCodes(), LsCatalogPicker(), LsQuickStore, persistedCodes()

### Community 100 - "Community 100"
Cohesion: 0.27
Nodes (3): Attachment, SurveyEdits, SurveyEditsTest

### Community 102 - "Community 102"
Cohesion: 0.29
Nodes (4): ArPlaneDiagnose, PlaneDesc, Stats, ArPlaneDiagnoseTest

### Community 103 - "Community 103"
Cohesion: 0.20
Nodes (7): Tag36h11, rotX(), rotY(), rotZ(), shade(), Sheet, sheet()

### Community 104 - "Community 104"
Cohesion: 0.24
Nodes (8): GnssClassifier, GnssObservation, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds, SolverSettings

### Community 107 - "Community 107"
Cohesion: 0.20
Nodes (8): Ids, Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro

### Community 110 - "Community 110"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 111 - "Community 111"
Cohesion: 0.36
Nodes (3): siteZoom(), ScaleZoom, ScaleZoomTest

### Community 112 - "Community 112"
Cohesion: 0.22
Nodes (6): PositionStatus, Source, AR, GPS, MANUAL, NONE

### Community 114 - "Community 114"
Cohesion: 0.39
Nodes (4): Counts, Level, Room, CountsTest

### Community 115 - "Community 115"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 116 - "Community 116"
Cohesion: 0.22
Nodes (9): publier_sans_maestro, on, push, workflow_dispatch, default, description, type, branches (+1 more)

### Community 118 - "Community 118"
Cohesion: 0.39
Nodes (5): MenuBox(), MenuItem(), ObjectMapMenu(), QuickAddMenu(), ShapeTextDialog()

### Community 119 - "Community 119"
Cohesion: 0.25
Nodes (8): Mode, CALIBRATE, DRAW, EXPORT, NONE, RELOCALIZE, SURVEY, SYNC

### Community 121 - "Community 121"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 122 - "Community 122"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 123 - "Community 123"
Cohesion: 0.43
Nodes (4): aimState(), ArControls(), ArLabels(), ArReticle()

### Community 130 - "Community 130"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 134 - "Community 134"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

## Knowledge Gaps
- **153 isolated node(s):** `Home`, `NewSite`, `Settings`, `Synchro`, `AboveFloor` (+148 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 663 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **96 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Enu` connect `Community 9` to `Community 0`, `Community 1`, `Community 2`, `Community 3`, `Community 8`, `Community 11`, `Community 14`, `Community 17`, `Community 22`, `Community 23`, `Community 26`, `Community 28`, `Community 31`, `Community 32`, `Community 36`, `Community 37`, `Community 38`, `Community 43`, `Community 44`, `Community 62`, `Community 65`, `Community 69`, `Community 70`, `Community 76`, `Community 85`, `Community 94`, `Community 100`, `Community 105`, `Community 120`?**
  _High betweenness centrality (0.074) - this node is a cross-community bridge._
- **What connects `Home`, `NewSite`, `Settings` to the rest of the system?**
  _153 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.07717171717171717 - nodes in this community are weakly interconnected._
- **Why does `LatLon` connect `Community 69` to `Community 0`, `Community 1`, `Community 129`, `Community 3`, `Community 5`, `Community 9`, `Community 11`, `Community 17`, `Community 31`, `Community 32`, `Community 38`, `Community 44`, `Community 45`, `Community 46`, `Community 47`, `Community 48`, `Community 57`, `Community 61`, `Community 62`, `Community 66`, `Community 76`, `Community 83`, `Community 92`, `Community 98`, `Community 106`?**
  _High betweenness centrality (0.066) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.05266106442577031 - nodes in this community are weakly interconnected._
- **Why does `Vec2` connect `Community 35` to `Community 0`, `Community 128`, `Community 3`, `Community 10`, `Community 11`, `Community 17`, `Community 22`, `Community 26`, `Community 28`, `Community 29`, `Community 31`, `Community 41`, `Community 43`, `Community 69`, `Community 76`, `Community 81`, `Community 84`, `Community 87`, `Community 94`, `Community 95`, `Community 96`, `Community 104`, `Community 105`, `Community 113`?**
  _High betweenness centrality (0.051) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.08578088578088579 - nodes in this community are weakly interconnected._