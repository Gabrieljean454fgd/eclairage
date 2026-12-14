# Graph Report - eclairage  (2026-12-14)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3347 nodes · 9858 edges · 199 communities (100 shown, 99 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 112 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `8ae76f7e`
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
- Community 98
- Community 99
- Community 100
- Community 101
- Community 102
- Community 103
- Community 104
- Community 105
- Community 106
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
- Community 189

## God Nodes (most connected - your core abstractions)
1. `Enu` - 166 edges
2. `V3` - 130 edges
3. `Vec2` - 103 edges
4. `SessionEvent` - 93 edges
5. `LatLon` - 81 edges
6. `BBox` - 79 edges
7. `SurveyEvent` - 66 edges
8. `SessionScreen()` - 63 edges
9. `Stamp` - 61 edges
10. `NearbyMesh` - 57 edges

## Surprising Connections (you probably didn't know these)
- `CalibMark` --references--> `Enu`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `ForcibleControlPoint` --references--> `PoseSample`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `ForcibleControlPoint` --references--> `ControlPointCheck`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/position/CalibrationChecks.kt
- `LiveState` --references--> `CorrectedPoint`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/compute/Compute.kt
- `LiveState` --references--> `Enu`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt

## Import Cycles
- None detected.

## Communities (199 total, 99 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.07
Nodes (47): collect(), _lonlat(), osm_rings(), _read_pairs(), run(), _add_annotation(), _attr_values(), DxfOptions (+39 more)

### Community 1 - "Community 1"
Cohesion: 0.08
Nodes (49): AimCue, CalibMark, ForcibleControlPoint, LiveState, CrsInfo, SessionData, AudioDetection, CalibrationEvent (+41 more)

### Community 2 - "Community 2"
Cohesion: 0.08
Nodes (13): Calibrator, SessionImporter, SessionReader, Streams, SessionStarted, TrackingState, DEGRADED, INITIALIZING (+5 more)

### Community 3 - "Community 3"
Cohesion: 0.08
Nodes (14): PoseGeometry, Relocalizer, TrajectoryCorrector, Segment, Summary, ControlPointFeatures, Repere, rd() (+6 more)

### Community 4 - "Community 4"
Cohesion: 0.06
Nodes (6): MainActivity, HomeScreen(), storageLabel(), TapMode, ORIGIN, RECT

### Community 5 - "Community 5"
Cohesion: 0.11
Nodes (6): SiteTarget, TargetNetwork, TargetNetworks, LegacyTarget, Merge, TargetNetworkTest

### Community 6 - "Community 6"
Cohesion: 0.08
Nodes (19): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+11 more)

### Community 7 - "Community 7"
Cohesion: 0.08
Nodes (16): cadastreTileSource(), OnlineTileSourceBase, MapCameraStore, Cam, MapPrefs, OfflineZone, Outcome, SiteTileCache (+8 more)

### Community 8 - "Community 8"
Cohesion: 0.10
Nodes (8): OsmClient, Fetched, BBox, OsmFeature, OsmSnapshot, OsmSelection, Footprint, SiteRectsTest

### Community 9 - "Community 9"
Cohesion: 0.13
Nodes (36): exif_time(), links_for_dxf(), validation_proposals(), _ascii(), _ifd(), iso(), jpeg(), _jpeg() (+28 more)

### Community 10 - "Community 10"
Cohesion: 0.07
Nodes (8): GpsRecorder, BootInfo, DeviceInfo, DeviceName, Ids, SitePosition, LocationListener, SettingsScreen()

### Community 11 - "Community 11"
Cohesion: 0.14
Nodes (5): NearbyMesh, LastRound, SimPeer, SlaveRecorder, UiState

### Community 12 - "Community 12"
Cohesion: 0.07
Nodes (8): BarItem(), LastDetails, Preset, decodeCodes(), encodeCodes(), LsCatalogPicker(), LsQuickStore, persistedCodes()

### Community 13 - "Community 13"
Cohesion: 0.11
Nodes (30): apply_validated(), _decide(), own(), score_photo(), apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract() (+22 more)

### Community 14 - "Community 14"
Cohesion: 0.09
Nodes (18): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+10 more)

### Community 15 - "Community 15"
Cohesion: 0.09
Nodes (15): Fix, MapAnchored, MapArrow, MapContent, MapLayers, MapLine, MapPoint, MapEventsReceiver (+7 more)

### Community 16 - "Community 16"
Cohesion: 0.07
Nodes (3): Frames, Releves, Ndjson

### Community 17 - "Community 17"
Cohesion: 0.12
Nodes (7): SessionJournal, CaptationJournalTest, Format01CompatTest, JournalExportTest, LongExportMain, ResumeSessionTest, SegmentFormatsTest

### Community 18 - "Community 18"
Cohesion: 0.09
Nodes (12): drawLsGlyph(), LsSymbol(), lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line (+4 more)

### Community 19 - "Community 19"
Cohesion: 0.07
Nodes (4): SensorRecorder, EndpointDiscoveryCallback, SensorEventListener, VisitEnd

### Community 20 - "Community 20"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 21 - "Community 21"
Cohesion: 0.11
Nodes (10): V3, ArMeasure, Tag36h11, rotX(), rotY(), rotZ(), shade(), Sheet (+2 more)

### Community 22 - "Community 22"
Cohesion: 0.13
Nodes (8): PlanPlacement, PlanTwoPointCalibration, Outcome, Done, Next, Rejected, PlanPlacementTest, PlanTwoPointCalibrationTest

### Community 23 - "Community 23"
Cohesion: 0.13
Nodes (12): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+4 more)

### Community 24 - "Community 24"
Cohesion: 0.18
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 25 - "Community 25"
Cohesion: 0.10
Nodes (7): GnssClassifier, GnssObservation, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds

### Community 26 - "Community 26"
Cohesion: 0.13
Nodes (5): ImuCsv, ImuSample, ExportZipTest, WeightBudgetTest, S

### Community 27 - "Community 27"
Cohesion: 0.12
Nodes (11): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, CalibrationSolver, Solution (+3 more)

### Community 28 - "Community 28"
Cohesion: 0.12
Nodes (6): Similarity2D, TwoMarkerRecal, Estimate, Observation, GeoTest, Recalage2ReperesTest

### Community 29 - "Community 29"
Cohesion: 0.14
Nodes (15): apply_clocks(), apply_decisions(), _file_ref(), _ifd(), link(), load_session(), main(), _ndjson() (+7 more)

### Community 30 - "Community 30"
Cohesion: 0.14
Nodes (4): AprilTagDetector, Detection, Gray, AprilTagRealImagesTest

### Community 31 - "Community 31"
Cohesion: 0.14
Nodes (11): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, FormatVersions, hex(), LoadedExport, SessionExporter (+3 more)

### Community 32 - "Community 32"
Cohesion: 0.15
Nodes (5): GeoJsonFeatures, GeoJsonSeq, GeoJsonSeqWriter, ReadResult, GeoJsonExportTest

### Community 33 - "Community 33"
Cohesion: 0.14
Nodes (5): FrameYaw, Sample, FrameYawWindow, GyroHeading, FrameYawTest

### Community 34 - "Community 34"
Cohesion: 0.12
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 35 - "Community 35"
Cohesion: 0.20
Nodes (4): Repository, ExportResult, ReimportResult, Site

### Community 36 - "Community 36"
Cohesion: 0.15
Nodes (5): downloadZone(), CacheManagerCallback, TileMath, ZoneDownload, BasemapsTest

### Community 37 - "Community 37"
Cohesion: 0.09
Nodes (9): LumiTheme(), MapFilters, themeBackground(), ThemeMode, DAY, NIGHT, NIGHT_RED, ThemePrefs (+1 more)

### Community 38 - "Community 38"
Cohesion: 0.09
Nodes (5): cell(), grid(), ruler_h(), ruler_v(), main()

### Community 39 - "Community 39"
Cohesion: 0.15
Nodes (5): CorrectedPoint, MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 42 - "Community 42"
Cohesion: 0.17
Nodes (3): ArGeometry, PlaneEq, ArGeometryTest

### Community 43 - "Community 43"
Cohesion: 0.18
Nodes (5): ControlPointCheck, Refusal, ControlPoint, ControlPointMismatchTest, FieldAnomaliesTest

### Community 44 - "Community 44"
Cohesion: 0.08
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 45 - "Community 45"
Cohesion: 0.17
Nodes (3): AddressHistory, SavedAddress, AddressHistoryTest

### Community 46 - "Community 46"
Cohesion: 0.11
Nodes (14): arrowIcon(), dashedDot(), dot(), Gesture, gp(), noteIcon(), OsmMap(), TilesOverlay (+6 more)

### Community 47 - "Community 47"
Cohesion: 0.17
Nodes (5): SurveyPositions, Resolved, Enu, Attachment, SurveyEvent

### Community 48 - "Community 48"
Cohesion: 0.16
Nodes (5): JumpWatch, Suspect, PoseJump, JumpWatchTest, PoseJumpTest

### Community 49 - "Community 49"
Cohesion: 0.17
Nodes (3): SegmentedAppender, NdjsonAppender, JournalSegmentsTest

### Community 51 - "Community 51"
Cohesion: 0.13
Nodes (12): SyncDisplay, Banner, Level, ERROR, OK, WAIT, Link, CONNECTED (+4 more)

### Community 52 - "Community 52"
Cohesion: 0.11
Nodes (3): BoundedApproximater, SiteTileProvider, TileCachePolicy

### Community 53 - "Community 53"
Cohesion: 0.21
Nodes (9): BigTool(), DrawPanel(), DrawState, SelectedShape(), SelectedShapeBar(), ShapeMover(), shapePoints(), SmallTool() (+1 more)

### Community 54 - "Community 54"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 55 - "Community 55"
Cohesion: 0.25
Nodes (3): IdFrame, Decoded, SyncAcousticTest

### Community 57 - "Community 57"
Cohesion: 0.19
Nodes (7): PlanarPose, Choice, Intrinsics, Pose, Sheet, TagTargets, Reading

### Community 58 - "Community 58"
Cohesion: 0.19
Nodes (6): SupportFromTilt, Support, MUR, PLAFOND, SOL, SupportFromTiltTest

### Community 59 - "Community 59"
Cohesion: 0.18
Nodes (8): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, MasterMesh, MeshLog, SyncMeshScreenTest, SyncMeshTest

### Community 61 - "Community 61"
Cohesion: 0.14
Nodes (4): aimState(), ArControls(), ArLabels(), ArReticle()

### Community 63 - "Community 63"
Cohesion: 0.15
Nodes (13): OsmElements, OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmMember (+5 more)

### Community 64 - "Community 64"
Cohesion: 0.20
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 65 - "Community 65"
Cohesion: 0.14
Nodes (6): chirp(), detect_chirps(), read_audio(), photo_hyperlinks(), to_dwg(), test_chirps_found_in_long_recording()

### Community 66 - "Community 66"
Cohesion: 0.23
Nodes (3): LsCatalog, LsItem, LsText

### Community 67 - "Community 67"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 68 - "Community 68"
Cohesion: 0.20
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 69 - "Community 69"
Cohesion: 0.16
Nodes (9): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+1 more)

### Community 70 - "Community 70"
Cohesion: 0.18
Nodes (6): Sketch, PolygonTap, ADD, CLOSE, IGNORE, Etape2Test

### Community 71 - "Community 71"
Cohesion: 0.22
Nodes (3): shapeLines(), ShapeEvent, Shapes

### Community 72 - "Community 72"
Cohesion: 0.18
Nodes (5): Clock, StampFactory, TimeMath, TimeTest, Clock

### Community 73 - "Community 73"
Cohesion: 0.18
Nodes (6): MenuBox(), MenuItem(), ObjectMapMenu(), QuickAddMenu(), ShapeTextDialog(), Details

### Community 74 - "Community 74"
Cohesion: 0.14
Nodes (5): envelope(), setOrigin(), setRect(), setRects(), Bboxes

### Community 76 - "Community 76"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 79 - "Community 79"
Cohesion: 0.22
Nodes (8): ChirpDetection, ChirpDetector, DeviceSyncLog, MultiChirp, Heard, SyncEstimator, SyncPairEstimate, SyncTest

### Community 80 - "Community 80"
Cohesion: 0.24
Nodes (4): HeardChirp, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 82 - "Community 82"
Cohesion: 0.32
Nodes (15): MeshMsg, ClockInfo, Hello, Media, Ping, Pong, Sensors, StartCapture (+7 more)

### Community 83 - "Community 83"
Cohesion: 0.23
Nodes (12): NearbyMeshSection(), SyncPanel(), rememberMeshNowNs(), SynchroBanner(), SynchroJournal(), SynchroPeerCard(), MasterPanel(), Prerequisites() (+4 more)

### Community 86 - "Community 86"
Cohesion: 0.27
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 87 - "Community 87"
Cohesion: 0.15
Nodes (12): SiteRects, Handle, E, MOVE, N, NE, NW, S (+4 more)

### Community 88 - "Community 88"
Cohesion: 0.17
Nodes (10): Capture, CAPTURING, IDLE, STOPPED, ClockAlign, ClockSample, Frame, NOT_SHARED (+2 more)

### Community 90 - "Community 90"
Cohesion: 0.18
Nodes (6): nearbyPermissions(), nearbyPermissionsGranted(), nearbyRadioPermissions(), SyncRole2, CAPTATION_ESCLAVE, SAISIE_MAITRE

### Community 91 - "Community 91"
Cohesion: 0.15
Nodes (8): Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro, KeepAwake()

### Community 92 - "Community 92"
Cohesion: 0.25
Nodes (7): alias_map(), _find_root(), load_package(), normalise(), Package, read_geojsonl(), sha256()

### Community 93 - "Community 93"
Cohesion: 0.23
Nodes (7): CatalogEntry, EquipmentCatalog, LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED

### Community 94 - "Community 94"
Cohesion: 0.21
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 95 - "Community 95"
Cohesion: 0.28
Nodes (5): TargetAdjust, Obs, Prior, Result, TargetAdjustTest

### Community 96 - "Community 96"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 99 - "Community 99"
Cohesion: 0.29
Nodes (6): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents

### Community 101 - "Community 101"
Cohesion: 0.17
Nodes (6): PositionStatus, Source, AR, GPS, MANUAL, NONE

### Community 104 - "Community 104"
Cohesion: 0.29
Nodes (4): ArPlaneDiagnose, PlaneDesc, Stats, ArPlaneDiagnoseTest

### Community 108 - "Community 108"
Cohesion: 0.22
Nodes (5): SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE, Notice

### Community 113 - "Community 113"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 116 - "Community 116"
Cohesion: 0.39
Nodes (4): Counts, Level, Room, CountsTest

### Community 118 - "Community 118"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 119 - "Community 119"
Cohesion: 0.22
Nodes (9): publier_sans_maestro, on, push, workflow_dispatch, default, description, type, branches (+1 more)

### Community 121 - "Community 121"
Cohesion: 0.25
Nodes (8): Tool, ANNOTATION, COMMENT, LINE, PLACE, POLYGON, SELECT, SHAPE

### Community 122 - "Community 122"
Cohesion: 0.25
Nodes (8): Mode, CALIBRATE, DRAW, EXPORT, NONE, RELOCALIZE, SURVEY, SYNC

### Community 123 - "Community 123"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 124 - "Community 124"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 128 - "Community 128"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 132 - "Community 132"
Cohesion: 0.40
Nodes (5): FingerPhase, CANCEL, DOWN, MOVE, UP

### Community 136 - "Community 136"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

### Community 138 - "Community 138"
Cohesion: 0.67
Nodes (3): EditPanel, EDIT, MOVE

## Knowledge Gaps
- **151 isolated node(s):** `AboveFloor`, `Unqualified`, `Grazing`, `Miss`, `Grazing` (+146 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 653 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **99 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Enu` connect `Community 47` to `Community 1`, `Community 2`, `Community 3`, `Community 4`, `Community 130`, `Community 8`, `Community 12`, `Community 14`, `Community 15`, `Community 16`, `Community 17`, `Community 20`, `Community 21`, `Community 22`, `Community 24`, `Community 25`, `Community 26`, `Community 28`, `Community 31`, `Community 32`, `Community 39`, `Community 50`, `Community 53`, `Community 70`, `Community 71`, `Community 81`, `Community 89`, `Community 95`, `Community 99`, `Community 101`, `Community 102`, `Community 117`?**
  _High betweenness centrality (0.096) - this node is a cross-community bridge._
- **What connects `AboveFloor`, `Unqualified`, `Grazing` to the rest of the system?**
  _151 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.06666666666666667 - nodes in this community are weakly interconnected._
- **Why does `V3` connect `Community 21` to `Community 1`, `Community 2`, `Community 99`, `Community 3`, `Community 42`, `Community 44`, `Community 76`, `Community 47`, `Community 84`, `Community 85`, `Community 54`, `Community 23`, `Community 25`, `Community 58`, `Community 28`, `Community 61`, `Community 94`, `Community 57`?**
  _High betweenness centrality (0.078) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.08291139240506329 - nodes in this community are weakly interconnected._
- **Why does `LatLon` connect `Community 15` to `Community 1`, `Community 2`, `Community 3`, `Community 4`, `Community 8`, `Community 10`, `Community 14`, `Community 25`, `Community 28`, `Community 35`, `Community 36`, `Community 39`, `Community 40`, `Community 45`, `Community 46`, `Community 47`, `Community 63`, `Community 70`, `Community 74`, `Community 78`, `Community 87`, `Community 99`, `Community 105`?**
  _High betweenness centrality (0.040) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.08099794941900205 - nodes in this community are weakly interconnected._