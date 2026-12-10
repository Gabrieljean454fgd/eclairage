# Graph Report - eclairage  (2026-12-10)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3255 nodes · 9546 edges · 182 communities (90 shown, 92 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 104 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `af26fa0d`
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
- Community 172

## God Nodes (most connected - your core abstractions)
1. `Enu` - 166 edges
2. `V3` - 130 edges
3. `Vec2` - 103 edges
4. `SessionEvent` - 90 edges
5. `LatLon` - 81 edges
6. `BBox` - 79 edges
7. `SurveyEvent` - 64 edges
8. `SessionScreen()` - 63 edges
9. `Stamp` - 61 edges
10. `NearbyMesh` - 57 edges

## Surprising Connections (you probably didn't know these)
- `Fix` --references--> `LatLon`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Platform.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `CatalogStore` --references--> `EquipmentCatalog`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/CatalogStore.kt → core/src/main/kotlin/app/lumisite/core/catalog/Catalog.kt
- `SyncPanel()` --calls--> `DeviceSyncLog`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/ui/SessionScreen.kt → core/src/main/kotlin/app/lumisite/core/sync/Sync.kt
- `ControlRow` --references--> `ControlPointEvent`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `LiveState` --references--> `LocalObservation`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt

## Import Cycles
- None detected.

## Communities (182 total, 92 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.06
Nodes (9): Frames, GeoJsonFeatures, GeoJsonSeqWriter, Zones, AudioOffset, GeoJsonClockOffsetTest, GeoJsonExportTest, ZoneEventTest (+1 more)

### Community 1 - "Community 1"
Cohesion: 0.09
Nodes (14): SessionImporter, SessionJournal, SessionReader, Streams, ImuSample, CaptationJournalTest, Format01CompatTest, JournalExportTest (+6 more)

### Community 2 - "Community 2"
Cohesion: 0.08
Nodes (18): SurveyPositions, Resolved, Enu, SessionEvent, ShapeEvent, SurveyEvent, TrackingState, DEGRADED (+10 more)

### Community 3 - "Community 3"
Cohesion: 0.04
Nodes (23): MainActivity, Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro (+15 more)

### Community 4 - "Community 4"
Cohesion: 0.05
Nodes (24): arrowIcon(), dashedDot(), dot(), FingerPhase, CANCEL, DOWN, MOVE, UP (+16 more)

### Community 5 - "Community 5"
Cohesion: 0.08
Nodes (38): AimCue, CalibMark, ForcibleControlPoint, LiveState, CrsInfo, Attachment, AudioDetection, CalibrationMethod (+30 more)

### Community 6 - "Community 6"
Cohesion: 0.09
Nodes (19): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+11 more)

### Community 7 - "Community 7"
Cohesion: 0.06
Nodes (7): ControlPointFeatures, Repere, rd(), GeoJsonSeq, Releves, LocalTangentPlane, ReadResult

### Community 8 - "Community 8"
Cohesion: 0.07
Nodes (9): TapMode, ORIGIN, RECT, MasterPanel(), Prerequisites(), SceneActive(), SlavePanel(), SynchroExportBar() (+1 more)

### Community 9 - "Community 9"
Cohesion: 0.08
Nodes (24): BarItem(), BigTool(), DrawPanel(), DrawState, EditPanel, EDIT, MOVE, LastDetails (+16 more)

### Community 10 - "Community 10"
Cohesion: 0.09
Nodes (4): Tag36h11, Chirp, MultiChirp, shade()

### Community 11 - "Community 11"
Cohesion: 0.14
Nodes (12): Calibrator, PoseGeometry, Relocalizer, CalibrationEvent, ControlPointEvent, LocalObservation, ReferencePoint, SessionStarted (+4 more)

### Community 12 - "Community 12"
Cohesion: 0.13
Nodes (6): NearbyMesh, LastRound, SimPeer, SlaveRecorder, UiState, VisitEnd

### Community 13 - "Community 13"
Cohesion: 0.08
Nodes (16): cadastreTileSource(), OnlineTileSourceBase, MapCameraStore, Cam, MapPrefs, OfflineZone, Outcome, SiteTileCache (+8 more)

### Community 14 - "Community 14"
Cohesion: 0.09
Nodes (21): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+13 more)

### Community 15 - "Community 15"
Cohesion: 0.09
Nodes (18): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+10 more)

### Community 16 - "Community 16"
Cohesion: 0.09
Nodes (11): GnssClassifier, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds, SolverSettings, HubElection (+3 more)

### Community 17 - "Community 17"
Cohesion: 0.07
Nodes (8): GpsRecorder, SensorRecorder, SensorEventListener, Clock, StampFactory, TimeMath, TimeTest, Clock

### Community 18 - "Community 18"
Cohesion: 0.13
Nodes (24): collect(), azimuth_to_rotation(), convergence_deg(), l93_to_lonlat(), lonlat_to_l93(), merge(), Obj, dxf_to_features() (+16 more)

### Community 19 - "Community 19"
Cohesion: 0.13
Nodes (26): apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract(), families_in(), iso_to_s(), main(), _norm() (+18 more)

### Community 20 - "Community 20"
Cohesion: 0.15
Nodes (6): TrajectoryCorrector, Segment, Summary, PoseSample, RebootOrderTest, SurveyPositionsTest

### Community 23 - "Community 23"
Cohesion: 0.13
Nodes (10): Vec2, TargetAdjust, Obs, Prior, Result, TwoMarkerRecal, Estimate, Observation (+2 more)

### Community 24 - "Community 24"
Cohesion: 0.09
Nodes (7): Captation, CaptationWriter, Ndjson, SegmentedAppender, SessionData, NdjsonAppender, GpsFix

### Community 25 - "Community 25"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 26 - "Community 26"
Cohesion: 0.06
Nodes (3): AndroidClock, EndpointDiscoveryCallback, LocationListener

### Community 27 - "Community 27"
Cohesion: 0.10
Nodes (12): SitePosition, Fix, aimState(), ArControls(), ArLabels(), ArReticle(), nearbyPermissions(), nearbyPermissionsGranted() (+4 more)

### Community 28 - "Community 28"
Cohesion: 0.12
Nodes (9): copy(), PlanPlacement, PlanTwoPointCalibration, Outcome, Done, Next, Rejected, PlanPlacementTest (+1 more)

### Community 29 - "Community 29"
Cohesion: 0.13
Nodes (10): OsmClient, Fetched, envelope(), setOrigin(), setRect(), setRects(), BBox, OsmSnapshot (+2 more)

### Community 30 - "Community 30"
Cohesion: 0.13
Nodes (15): apply_validated(), _lonlat(), main(), osm_rings(), _read_pairs(), run(), to_dwg(), write_counts_csv() (+7 more)

### Community 31 - "Community 31"
Cohesion: 0.11
Nodes (16): LatLon, Wgs84, Ecef, SiteRects, Handle, E, MOVE, N (+8 more)

### Community 32 - "Community 32"
Cohesion: 0.18
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 33 - "Community 33"
Cohesion: 0.11
Nodes (17): _add_annotation(), _attr_values(), DxfOptions, DxfStats, _ensure_attdefs(), generate(), _legend(), _remove_geodata() (+9 more)

### Community 34 - "Community 34"
Cohesion: 0.10
Nodes (6): BootInfo, DeviceInfo, DeviceName, Ids, LocationListener, SettingsScreen()

### Community 35 - "Community 35"
Cohesion: 0.18
Nodes (4): Repository, ExportResult, ReimportResult, Site

### Community 36 - "Community 36"
Cohesion: 0.10
Nodes (7): SynchroService, SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE, Notice, SyncServiceTest

### Community 37 - "Community 37"
Cohesion: 0.13
Nodes (5): FrameYaw, Sample, FrameYawWindow, GyroHeading, FrameYawTest

### Community 39 - "Community 39"
Cohesion: 0.14
Nodes (4): AprilTagDetector, Detection, Gray, AprilTagRealImagesTest

### Community 40 - "Community 40"
Cohesion: 0.12
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 41 - "Community 41"
Cohesion: 0.10
Nodes (8): Copied, displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write(), writeText()

### Community 42 - "Community 42"
Cohesion: 0.10
Nodes (12): PositionStatus, Source, AR, GPS, MANUAL, NONE, Sketch, PolygonTap (+4 more)

### Community 43 - "Community 43"
Cohesion: 0.15
Nodes (11): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, FormatVersions, hex(), LoadedExport, SessionExporter (+3 more)

### Community 44 - "Community 44"
Cohesion: 0.13
Nodes (8): CallCapReached, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 45 - "Community 45"
Cohesion: 0.17
Nodes (3): GnssObservation, PositioningTest, RecalageMultiPointTest

### Community 46 - "Community 46"
Cohesion: 0.15
Nodes (5): downloadZone(), CacheManagerCallback, TileMath, ZoneDownload, BasemapsTest

### Community 47 - "Community 47"
Cohesion: 0.12
Nodes (15): SynchroPeerCard(), SyncDisplay, Banner, Level, ERROR, OK, WAIT, Frame (+7 more)

### Community 48 - "Community 48"
Cohesion: 0.15
Nodes (5): CorrectedPoint, MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 49 - "Community 49"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 50 - "Community 50"
Cohesion: 0.08
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 51 - "Community 51"
Cohesion: 0.12
Nodes (5): decodeCodes(), encodeCodes(), LsCatalogPicker(), LsQuickStore, persistedCodes()

### Community 52 - "Community 52"
Cohesion: 0.17
Nodes (3): ArGeometry, PlaneEq, ArGeometryTest

### Community 54 - "Community 54"
Cohesion: 0.18
Nodes (23): Capture, CAPTURING, IDLE, STOPPED, MeshMsg, ClockInfo, Hello, Media (+15 more)

### Community 55 - "Community 55"
Cohesion: 0.14
Nodes (10): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, ClockAlign, ClockSample, MasterMesh, MeshLog (+2 more)

### Community 56 - "Community 56"
Cohesion: 0.16
Nodes (5): JumpWatch, Suspect, PoseJump, JumpWatchTest, PoseJumpTest

### Community 57 - "Community 57"
Cohesion: 0.18
Nodes (6): Similarity2D, ControlPointCheck, Refusal, CalibrationSolver, ControlPoint, FieldAnomaliesTest

### Community 58 - "Community 58"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 59 - "Community 59"
Cohesion: 0.19
Nodes (3): AddressHistory, SavedAddress, AddressHistoryTest

### Community 61 - "Community 61"
Cohesion: 0.18
Nodes (3): LsCatalog, LsItem, LsText

### Community 62 - "Community 62"
Cohesion: 0.19
Nodes (6): SupportFromTilt, Support, MUR, PLAFOND, SOL, SupportFromTiltTest

### Community 63 - "Community 63"
Cohesion: 0.12
Nodes (3): drawLsGlyph(), LsSymbol(), ToolIcons

### Community 64 - "Community 64"
Cohesion: 0.19
Nodes (7): PlanarPose, Choice, Intrinsics, Pose, Sheet, TagTargets, Reading

### Community 65 - "Community 65"
Cohesion: 0.19
Nodes (3): ArMeasure, ArSymbols, ArDonneesTest

### Community 67 - "Community 67"
Cohesion: 0.20
Nodes (5): HeardChirp, SensorInventory, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 68 - "Community 68"
Cohesion: 0.15
Nodes (9): lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line, Poly, Rect (+1 more)

### Community 69 - "Community 69"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 70 - "Community 70"
Cohesion: 0.16
Nodes (5): MenuBox(), MenuItem(), ObjectMapMenu(), QuickAddMenu(), ShapeTextDialog()

### Community 71 - "Community 71"
Cohesion: 0.18
Nodes (3): LsCatalogException, LsRecents, LsCatalogTest

### Community 72 - "Community 72"
Cohesion: 0.20
Nodes (5): MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 73 - "Community 73"
Cohesion: 0.22
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 74 - "Community 74"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 75 - "Community 75"
Cohesion: 0.18
Nodes (6): LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED, CatalogTest

### Community 77 - "Community 77"
Cohesion: 0.19
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 78 - "Community 78"
Cohesion: 0.24
Nodes (4): ChirpDetection, Heard, SyncAcousticTest, SyncTimingTest

### Community 79 - "Community 79"
Cohesion: 0.22
Nodes (4): TargetNetwork, TargetNetworks, LegacyTarget, Merge

### Community 81 - "Community 81"
Cohesion: 0.21
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 82 - "Community 82"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 83 - "Community 83"
Cohesion: 0.21
Nodes (3): Heard, Round, VoiceRecorder

### Community 84 - "Community 84"
Cohesion: 0.29
Nodes (6): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents

### Community 85 - "Community 85"
Cohesion: 0.25
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 88 - "Community 88"
Cohesion: 0.29
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 89 - "Community 89"
Cohesion: 0.33
Nodes (4): FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 95 - "Community 95"
Cohesion: 0.33
Nodes (3): OsmFeature, OsmSelection, Footprint

### Community 98 - "Community 98"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 105 - "Community 105"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 106 - "Community 106"
Cohesion: 0.22
Nodes (9): publier_sans_maestro, on, push, workflow_dispatch, default, description, type, branches (+1 more)

### Community 108 - "Community 108"
Cohesion: 0.25
Nodes (8): Mode, CALIBRATE, DRAW, EXPORT, NONE, RELOCALIZE, SURVEY, SYNC

### Community 110 - "Community 110"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 111 - "Community 111"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 115 - "Community 115"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 118 - "Community 118"
Cohesion: 0.67
Nodes (3): ArPlaneDiagnose, PlaneDesc, Stats

### Community 120 - "Community 120"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

## Knowledge Gaps
- **151 isolated node(s):** `AboveFloor`, `Unqualified`, `Home`, `NewSite`, `Settings` (+146 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 635 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **92 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Enu` connect `Community 2` to `Community 0`, `Community 1`, `Community 5`, `Community 6`, `Community 7`, `Community 8`, `Community 9`, `Community 10`, `Community 11`, `Community 14`, `Community 16`, `Community 20`, `Community 23`, `Community 25`, `Community 28`, `Community 31`, `Community 32`, `Community 38`, `Community 42`, `Community 43`, `Community 48`, `Community 65`, `Community 84`, `Community 86`, `Community 93`, `Community 94`, `Community 95`?**
  _High betweenness centrality (0.097) - this node is a cross-community bridge._
- **What connects `AboveFloor`, `Unqualified`, `Home` to the rest of the system?**
  _151 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.06421052631578947 - nodes in this community are weakly interconnected._
- **Why does `V3` connect `Community 6` to `Community 64`, `Community 65`, `Community 2`, `Community 5`, `Community 74`, `Community 10`, `Community 11`, `Community 16`, `Community 80`, `Community 50`, `Community 81`, `Community 84`, `Community 52`, `Community 20`, `Community 58`, `Community 27`, `Community 62`?**
  _High betweenness centrality (0.069) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.08525149190110827 - nodes in this community are weakly interconnected._
- **Why does `Vec2` connect `Community 23` to `Community 5`, `Community 6`, `Community 7`, `Community 103`, `Community 37`, `Community 10`, `Community 11`, `Community 77`, `Community 14`, `Community 79`, `Community 16`, `Community 45`, `Community 84`, `Community 21`, `Community 25`, `Community 93`, `Community 57`?**
  _High betweenness centrality (0.063) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.07945566286215978 - nodes in this community are weakly interconnected._