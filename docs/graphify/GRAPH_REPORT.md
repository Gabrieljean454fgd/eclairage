# Graph Report - eclairage  (2026-12-19)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3430 nodes · 10080 edges · 198 communities (102 shown, 96 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 113 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `69ee0b59`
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
- Community 94
- Community 95
- Community 96
- Community 97
- Community 98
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
- Community 187
- Community 188

## God Nodes (most connected - your core abstractions)
1. `Enu` - 168 edges
2. `V3` - 130 edges
3. `Vec2` - 119 edges
4. `SessionEvent` - 95 edges
5. `LatLon` - 81 edges
6. `BBox` - 79 edges
7. `SurveyEvent` - 66 edges
8. `SessionScreen()` - 63 edges
9. `Stamp` - 61 edges
10. `NearbyMesh` - 57 edges

## Surprising Connections (you probably didn't know these)
- `GpsRecorder` --references--> `StampFactory`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/capture/GpsRecorder.kt → core/src/main/kotlin/app/lumisite/core/time/Time.kt
- `CatalogStore` --references--> `EquipmentCatalog`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/CatalogStore.kt → core/src/main/kotlin/app/lumisite/core/catalog/Catalog.kt
- `CatalogStore` --references--> `LsCatalog`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/CatalogStore.kt → core/src/main/kotlin/app/lumisite/core/catalog/LsCatalog.kt
- `ControlRow` --references--> `ControlPointEvent`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `Fix` --references--> `LatLon`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Platform.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt

## Import Cycles
- None detected.

## Communities (198 total, 96 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.05
Nodes (3): HomeScreen(), storageLabel(), ToolIcons

### Community 1 - "Community 1"
Cohesion: 0.06
Nodes (9): Frames, GeoJsonFeatures, GeoJsonSeqWriter, Zones, AudioOffset, GeoJsonClockOffsetTest, GeoJsonExportTest, ZoneEventTest (+1 more)

### Community 2 - "Community 2"
Cohesion: 0.08
Nodes (12): Calibrator, GeoJsonSeq, SessionReader, Streams, TrackingState, DEGRADED, INITIALIZING, LOST (+4 more)

### Community 3 - "Community 3"
Cohesion: 0.07
Nodes (13): CaptationWriter, Ndjson, SegmentedAppender, SessionJournal, NdjsonAppender, ReadResult, CaptationJournalTest, JournalExportTest (+5 more)

### Community 4 - "Community 4"
Cohesion: 0.09
Nodes (27): AimCue, CalibMark, ForcibleControlPoint, LiveState, Enu, AudioDetection, ControlPoint, ControlPointEvent (+19 more)

### Community 5 - "Community 5"
Cohesion: 0.06
Nodes (10): SurveyPositions, Resolved, ControlPointFeatures, Repere, rd(), Releves, Angles, Attachment (+2 more)

### Community 6 - "Community 6"
Cohesion: 0.09
Nodes (29): collect(), _lonlat(), osm_rings(), run(), azimuth_to_rotation(), convergence_deg(), fit_similarity(), l93_to_lonlat() (+21 more)

### Community 7 - "Community 7"
Cohesion: 0.08
Nodes (23): BarItem(), BigTool(), DrawPanel(), DrawState, EditPanel, EDIT, MOVE, LastDetails (+15 more)

### Community 8 - "Community 8"
Cohesion: 0.12
Nodes (6): NearbyMesh, LastRound, SimPeer, SlaveRecorder, UiState, VisitEnd

### Community 9 - "Community 9"
Cohesion: 0.05
Nodes (21): MainActivity, Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro (+13 more)

### Community 10 - "Community 10"
Cohesion: 0.12
Nodes (6): SiteTarget, TargetNetwork, TargetNetworks, LegacyTarget, Merge, TargetNetworkTest

### Community 11 - "Community 11"
Cohesion: 0.09
Nodes (21): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+13 more)

### Community 12 - "Community 12"
Cohesion: 0.13
Nodes (36): exif_time(), _ifd(), read_exif(), _ascii(), _ifd(), iso(), jpeg(), _jpeg() (+28 more)

### Community 13 - "Community 13"
Cohesion: 0.08
Nodes (17): Fix, arrowIcon(), dashedDot(), dot(), Gesture, gp(), MapAnchored, noteIcon() (+9 more)

### Community 14 - "Community 14"
Cohesion: 0.10
Nodes (9): SupportFromTilt, Support, MUR, PLAFOND, SOL, AddressHistory, SavedAddress, AddressHistoryTest (+1 more)

### Community 15 - "Community 15"
Cohesion: 0.11
Nodes (30): apply_validated(), _decide(), own(), score_photo(), apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract() (+22 more)

### Community 16 - "Community 16"
Cohesion: 0.08
Nodes (13): drawLsGlyph(), LsSymbol(), lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line (+5 more)

### Community 17 - "Community 17"
Cohesion: 0.08
Nodes (13): aimState(), ArControls(), ArLabels(), ArReticle(), nearbyPermissions(), nearbyPermissionsGranted(), nearbyRadioPermissions(), SynchroBanner() (+5 more)

### Community 18 - "Community 18"
Cohesion: 0.08
Nodes (5): BoundedApproximater, cadastreTileSource(), OnlineTileSourceBase, SiteTileCache, SiteTileProvider

### Community 19 - "Community 19"
Cohesion: 0.09
Nodes (14): MapCameraStore, Cam, MapPrefs, OfflineZone, Outcome, tileSourceFor(), OnlineTileSourceBase, OnlineTileSourceBase (+6 more)

### Community 20 - "Community 20"
Cohesion: 0.13
Nodes (11): downloadZone(), envelope(), setOrigin(), setRect(), setRects(), TileCachePolicy, TileMath, ZoneDownload (+3 more)

### Community 21 - "Community 21"
Cohesion: 0.06
Nodes (13): shapeLines(), FingerPhase, CANCEL, DOWN, MOVE, UP, LayerGroup, MapArrow (+5 more)

### Community 22 - "Community 22"
Cohesion: 0.16
Nodes (8): PoseGeometry, Relocalizer, LocalObservation, ReferencePoint, CalibrationTest, main(), RebootOrderTest, ResumeSessionTest

### Community 23 - "Community 23"
Cohesion: 0.11
Nodes (16): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, FormatVersions, hex(), LoadedExport, SessionExporter (+8 more)

### Community 24 - "Community 24"
Cohesion: 0.09
Nodes (16): OsmFeature, OsmSelection, Footprint, SiteRects, Handle, E, MOVE, N (+8 more)

### Community 25 - "Community 25"
Cohesion: 0.17
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 26 - "Community 26"
Cohesion: 0.07
Nodes (4): SensorRecorder, DeviceInfo, EndpointDiscoveryCallback, SensorEventListener

### Community 27 - "Community 27"
Cohesion: 0.13
Nodes (10): CalibrationSolver, GnssClassifier, GnssObservation, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds (+2 more)

### Community 28 - "Community 28"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 29 - "Community 29"
Cohesion: 0.12
Nodes (19): main(), _read_pairs(), _add_annotation(), _attr_values(), DxfOptions, DxfStats, _ensure_attdefs(), generate() (+11 more)

### Community 30 - "Community 30"
Cohesion: 0.13
Nodes (12): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+4 more)

### Community 31 - "Community 31"
Cohesion: 0.14
Nodes (3): V3, ArDrapeauxPlafondTest, PlanarPoseTest

### Community 32 - "Community 32"
Cohesion: 0.09
Nodes (7): AndroidClock, BootInfo, DeviceName, Ids, SitePosition, LocationListener, SettingsScreen()

### Community 33 - "Community 33"
Cohesion: 0.17
Nodes (4): Repository, ExportResult, ReimportResult, Site

### Community 34 - "Community 34"
Cohesion: 0.11
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 35 - "Community 35"
Cohesion: 0.18
Nodes (7): CorrectedPoint, TrajectoryCorrector, Segment, Summary, LocalTangentPlane, PoseSample, SurveyPositionsTest

### Community 36 - "Community 36"
Cohesion: 0.14
Nodes (8): PlanPlacement, PlanTwoPointCalibration, Outcome, Done, Next, Rejected, PlanPlacementTest, PlanTwoPointCalibrationTest

### Community 37 - "Community 37"
Cohesion: 0.12
Nodes (16): photo_hyperlinks(), to_dwg(), apply_clocks(), apply_decisions(), _file_ref(), link(), links_for_dxf(), load_session() (+8 more)

### Community 38 - "Community 38"
Cohesion: 0.12
Nodes (3): OsmClient, Fetched, OsmSnapshot

### Community 39 - "Community 39"
Cohesion: 0.10
Nodes (6): siteZoom(), ScaleZoom, DragMove, ScreenProjection, DragMoveTest, ScaleZoomTest

### Community 41 - "Community 41"
Cohesion: 0.14
Nodes (4): AprilTagDetector, Detection, Gray, AprilTagRealImagesTest

### Community 42 - "Community 42"
Cohesion: 0.16
Nodes (10): CalibrationEvent, CalibrationMethod, MULTI_POINT, ONE_POINT_HEADING, TWO_POINTS, TWO_POINTS_KNOWN_DISTANCE, ImuSample, SessionStarted (+2 more)

### Community 43 - "Community 43"
Cohesion: 0.14
Nodes (5): FrameYaw, Sample, FrameYawWindow, GyroHeading, FrameYawTest

### Community 44 - "Community 44"
Cohesion: 0.10
Nodes (12): PositionStatus, Source, AR, GPS, MANUAL, NONE, Sketch, PolygonTap (+4 more)

### Community 45 - "Community 45"
Cohesion: 0.17
Nodes (6): Similarity2D, Vec2, TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest

### Community 46 - "Community 46"
Cohesion: 0.14
Nodes (11): CrsInfo, Device, SessionHeader, Clock, Stamp, StampFactory, TimeBase, TimeMath (+3 more)

### Community 47 - "Community 47"
Cohesion: 0.15
Nodes (5): ClockAlign, ClockSample, MasterMesh, SyncMeshTest, SyncProtoTest

### Community 48 - "Community 48"
Cohesion: 0.16
Nodes (3): ArGeometry, PlaneEq, ArGeometryTest

### Community 49 - "Community 49"
Cohesion: 0.12
Nodes (14): SyncDisplay, Banner, Level, ERROR, OK, WAIT, Frame, NOT_SHARED (+6 more)

### Community 50 - "Community 50"
Cohesion: 0.16
Nodes (8): OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 51 - "Community 51"
Cohesion: 0.18
Nodes (5): ControlPointCheck, Refusal, ControlPoint, ControlPointMismatchTest, FieldAnomaliesTest

### Community 52 - "Community 52"
Cohesion: 0.18
Nodes (21): Capture, CAPTURING, IDLE, STOPPED, MeshMsg, ClockInfo, Hello, Media (+13 more)

### Community 53 - "Community 53"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 54 - "Community 54"
Cohesion: 0.12
Nodes (5): decodeCodes(), encodeCodes(), LsCatalogPicker(), LsQuickStore, persistedCodes()

### Community 55 - "Community 55"
Cohesion: 0.16
Nodes (3): ArMeasure, ArSymbols, ArDonneesTest

### Community 56 - "Community 56"
Cohesion: 0.16
Nodes (5): JumpWatch, Suspect, PoseJump, JumpWatchTest, PoseJumpTest

### Community 59 - "Community 59"
Cohesion: 0.09
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 60 - "Community 60"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 61 - "Community 61"
Cohesion: 0.15
Nodes (4): MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 63 - "Community 63"
Cohesion: 0.19
Nodes (7): PlanarPose, Choice, Intrinsics, Pose, Sheet, TagTargets, Reading

### Community 64 - "Community 64"
Cohesion: 0.15
Nodes (9): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+1 more)

### Community 65 - "Community 65"
Cohesion: 0.20
Nodes (3): LsCatalog, LsItem, LsText

### Community 66 - "Community 66"
Cohesion: 0.20
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 67 - "Community 67"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 68 - "Community 68"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 69 - "Community 69"
Cohesion: 0.22
Nodes (6): Chirp, ChirpDetection, MultiChirp, Heard, SyncAcousticTest, SyncTimingTest

### Community 70 - "Community 70"
Cohesion: 0.22
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 71 - "Community 71"
Cohesion: 0.14
Nodes (8): LocationListener, rememberMeshNowNs(), MasterPanel(), Prerequisites(), SceneActive(), SlavePanel(), SynchroExportBar(), SyncScreen()

### Community 72 - "Community 72"
Cohesion: 0.16
Nodes (6): SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE, Notice, SyncServiceTest

### Community 73 - "Community 73"
Cohesion: 0.18
Nodes (3): LsCatalogException, LsRecents, LsCatalogTest

### Community 74 - "Community 74"
Cohesion: 0.23
Nodes (5): ResumableExport, FilterInputStream, MediaSummary, Progress, Result

### Community 75 - "Community 75"
Cohesion: 0.24
Nodes (8): alias_map(), _find_root(), load_package(), normalise(), Package, read_geojsonl(), sha256(), _root_dir()

### Community 77 - "Community 77"
Cohesion: 0.19
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 78 - "Community 78"
Cohesion: 0.19
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 79 - "Community 79"
Cohesion: 0.24
Nodes (3): ZipAppender, Counting, Hashing

### Community 80 - "Community 80"
Cohesion: 0.27
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 81 - "Community 81"
Cohesion: 0.22
Nodes (5): PoseJumpPolicy, Action, CARRY, FLAG_ONLY, PoseJumpPolicyTest

### Community 82 - "Community 82"
Cohesion: 0.28
Nodes (5): TargetAdjust, Obs, Prior, Result, TargetAdjustTest

### Community 83 - "Community 83"
Cohesion: 0.28
Nodes (5): ChirpDetector, DeviceSyncLog, SyncEstimator, SyncPairEstimate, SyncTest

### Community 84 - "Community 84"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 86 - "Community 86"
Cohesion: 0.29
Nodes (6): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents

### Community 87 - "Community 87"
Cohesion: 0.31
Nodes (4): HeardChirp, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 88 - "Community 88"
Cohesion: 0.25
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 91 - "Community 91"
Cohesion: 0.29
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 95 - "Community 95"
Cohesion: 0.29
Nodes (4): ArPlaneDiagnose, PlaneDesc, Stats, ArPlaneDiagnoseTest

### Community 98 - "Community 98"
Cohesion: 0.24
Nodes (6): SyncRole, EMITTER, PARTICIPANT, RECEIVER, SyncReciprocity, SyncReciprocityTest

### Community 101 - "Community 101"
Cohesion: 0.22
Nodes (7): Tag36h11, rotX(), rotY(), rotZ(), shade(), Sheet, sheet()

### Community 105 - "Community 105"
Cohesion: 0.27
Nodes (6): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, MeshLog, SyncMeshScreenTest

### Community 107 - "Community 107"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 113 - "Community 113"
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

### Community 126 - "Community 126"
Cohesion: 0.29
Nodes (7): Step, ASSEMBLAGE, COPIE, INSTANTANE, PREPARATION, TERMINE, VERIFICATION

### Community 127 - "Community 127"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 129 - "Community 129"
Cohesion: 0.33
Nodes (5): LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED

### Community 133 - "Community 133"
Cohesion: 0.83
Nodes (3): ExportEntryRecord, ExportInput, ResumableManifest

### Community 135 - "Community 135"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

### Community 137 - "Community 137"
Cohesion: 0.67
Nodes (3): TapMode, ORIGIN, RECT

## Knowledge Gaps
- **153 isolated node(s):** `AboveFloor`, `Unqualified`, `Grazing`, `Miss`, `Grazing` (+148 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 664 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **96 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Enu` connect `Community 4` to `Community 0`, `Community 1`, `Community 2`, `Community 3`, `Community 5`, `Community 7`, `Community 11`, `Community 13`, `Community 22`, `Community 23`, `Community 24`, `Community 25`, `Community 28`, `Community 31`, `Community 35`, `Community 36`, `Community 39`, `Community 40`, `Community 42`, `Community 44`, `Community 45`, `Community 55`, `Community 58`, `Community 61`, `Community 82`, `Community 86`, `Community 103`?**
  _High betweenness centrality (0.079) - this node is a cross-community bridge._
- **What connects `AboveFloor`, `Unqualified`, `Grazing` to the rest of the system?**
  _153 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.05030864197530864 - nodes in this community are weakly interconnected._
- **Why does `Vec2` connect `Community 45` to `Community 2`, `Community 4`, `Community 5`, `Community 10`, `Community 11`, `Community 13`, `Community 22`, `Community 27`, `Community 28`, `Community 31`, `Community 35`, `Community 51`, `Community 58`, `Community 64`, `Community 77`, `Community 81`, `Community 82`, `Community 86`, `Community 96`, `Community 110`, `Community 114`?**
  _High betweenness centrality (0.070) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.06260406260406261 - nodes in this community are weakly interconnected._
- **Why does `V3` connect `Community 31` to `Community 2`, `Community 35`, `Community 4`, `Community 5`, `Community 68`, `Community 101`, `Community 45`, `Community 14`, `Community 78`, `Community 48`, `Community 17`, `Community 86`, `Community 55`, `Community 58`, `Community 59`, `Community 60`, `Community 30`, `Community 63`?**
  _High betweenness centrality (0.054) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.07928913192071087 - nodes in this community are weakly interconnected._