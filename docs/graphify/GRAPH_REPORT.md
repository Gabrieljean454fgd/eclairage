# Graph Report - eclairage  (2026-12-30)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3550 nodes · 10456 edges · 202 communities (98 shown, 104 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 121 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `5e56ee94`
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
- Community 190
- Community 191
- Community 192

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

## Communities (202 total, 104 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.06
Nodes (14): TrackingState, DEGRADED, INITIALIZING, LOST, STOPPED, TRACKING, UNAVAILABLE, CalibrationTexts (+6 more)

### Community 1 - "Community 1"
Cohesion: 0.04
Nodes (13): BarItem(), BigTool(), LastDetails, Preset, Tool, ANNOTATION, COMMENT, LINE (+5 more)

### Community 2 - "Community 2"
Cohesion: 0.05
Nodes (23): drawLsGlyph(), LsSymbol(), lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line (+15 more)

### Community 3 - "Community 3"
Cohesion: 0.10
Nodes (31): AudioDetection, CalibrationEvent, CalibrationMethod, MULTI_POINT, ONE_POINT_HEADING, TWO_POINTS, TWO_POINTS_KNOWN_DISTANCE, ControlPoint (+23 more)

### Community 4 - "Community 4"
Cohesion: 0.06
Nodes (17): JumpWatch, Suspect, PoseJump, SupportFromTilt, Support, MUR, PLAFOND, SOL (+9 more)

### Community 5 - "Community 5"
Cohesion: 0.04
Nodes (23): MainActivity, Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro (+15 more)

### Community 6 - "Community 6"
Cohesion: 0.06
Nodes (21): rd(), ExportEntryRecord, ExportInput, Releves, ResumableExport, FilterInputStream, MediaSummary, Progress (+13 more)

### Community 7 - "Community 7"
Cohesion: 0.06
Nodes (19): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+11 more)

### Community 8 - "Community 8"
Cohesion: 0.05
Nodes (24): shapeLines(), arrowIcon(), dashedDot(), dot(), FingerPhase, CANCEL, DOWN, MOVE (+16 more)

### Community 9 - "Community 9"
Cohesion: 0.08
Nodes (8): AprilTagDetector, Detection, Gray, InventoryCsv, Photo, Row, AprilTagRealImagesTest, InventoryCsvTest

### Community 10 - "Community 10"
Cohesion: 0.09
Nodes (15): DerivedSummary, DxfPreparation, FileEntry, FormatVersions, hex(), LoadedExport, SessionExporter, Progress (+7 more)

### Community 11 - "Community 11"
Cohesion: 0.07
Nodes (19): Counts, Level, Room, PointNumbers, Parsed, SerialPlacement, Draft, Reason (+11 more)

### Community 12 - "Community 12"
Cohesion: 0.10
Nodes (11): ImuCsv, Ndjson, SessionJournal, SessionReader, Streams, ImuSample, CaptationJournalTest, JournalSegmentsTest (+3 more)

### Community 13 - "Community 13"
Cohesion: 0.12
Nodes (6): AndroidClock, NearbyMesh, SimPeer, SlaveRecorder, LocationListener, UiState

### Community 14 - "Community 14"
Cohesion: 0.09
Nodes (21): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+13 more)

### Community 15 - "Community 15"
Cohesion: 0.10
Nodes (29): apply_validated(), collect(), _lonlat(), main(), osm_rings(), photo_hyperlinks(), _read_pairs(), run() (+21 more)

### Community 16 - "Community 16"
Cohesion: 0.11
Nodes (26): l93_to_lonlat(), alias_map(), load_package(), normalise(), read_geojsonl(), sha256(), extract(), dxf_to_features() (+18 more)

### Community 18 - "Community 18"
Cohesion: 0.12
Nodes (11): ChirpDetection, ChirpDetector, DeviceSyncLog, IdFrame, Decoded, Heard, SyncEstimator, SyncPairEstimate (+3 more)

### Community 19 - "Community 19"
Cohesion: 0.14
Nodes (35): exif_time(), validation_proposals(), _ascii(), _ifd(), iso(), jpeg(), _jpeg(), jpeg_without_exif() (+27 more)

### Community 20 - "Community 20"
Cohesion: 0.07
Nodes (8): ExportJobs, SynchroService, SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE, Notice, SyncServiceTest

### Community 21 - "Community 21"
Cohesion: 0.10
Nodes (8): LatLon, LocalTangentPlane, Wgs84, Ecef, DragMove, ScreenProjection, DragMoveTest, GeoTest

### Community 23 - "Community 23"
Cohesion: 0.15
Nodes (8): TrajectoryCorrector, Segment, Summary, SurveyPositions, Resolved, SurveyEvent, ResumeSessionTest, SurveyPositionsTest

### Community 24 - "Community 24"
Cohesion: 0.10
Nodes (15): AimCue, CalibMark, ForcibleControlPoint, LiveState, PoseGeometry, Relocalizer, CrsInfo, SessionData (+7 more)

### Community 25 - "Community 25"
Cohesion: 0.17
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 26 - "Community 26"
Cohesion: 0.13
Nodes (10): CalibrationSolver, GnssClassifier, GnssObservation, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds (+2 more)

### Community 27 - "Community 27"
Cohesion: 0.12
Nodes (24): _decide(), score_photo(), apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), families_in(), iso_to_s(), main() (+16 more)

### Community 28 - "Community 28"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 29 - "Community 29"
Cohesion: 0.12
Nodes (12): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+4 more)

### Community 30 - "Community 30"
Cohesion: 0.16
Nodes (4): Repository, ExportResult, ReimportResult, Site

### Community 31 - "Community 31"
Cohesion: 0.08
Nodes (6): ControlPointFeatures, Repere, Angles, Item, Report, Row

### Community 32 - "Community 32"
Cohesion: 0.07
Nodes (9): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark, ArPlaneDiagnose, PlaneDesc, Stats (+1 more)

### Community 33 - "Community 33"
Cohesion: 0.12
Nodes (17): _find_root(), apply_clocks(), apply_decisions(), _file_ref(), _ifd(), link(), own(), load_session() (+9 more)

### Community 34 - "Community 34"
Cohesion: 0.16
Nodes (4): DerivedSurveyPoint, Enu, Zones, ZoneEventTest

### Community 36 - "Community 36"
Cohesion: 0.15
Nodes (9): OsmClient, Fetched, envelope(), setOrigin(), setRect(), setRects(), BBox, OsmSnapshot (+1 more)

### Community 37 - "Community 37"
Cohesion: 0.09
Nodes (7): BootInfo, DeviceName, Ids, SitePosition, Fix, LocationListener, SettingsScreen()

### Community 38 - "Community 38"
Cohesion: 0.12
Nodes (17): nearbyPermissions(), nearbyPermissionsGranted(), nearbyRadioPermissions(), rememberMeshNowNs(), SynchroBanner(), SynchroJournal(), SynchroPeerCard(), MasterPanel() (+9 more)

### Community 39 - "Community 39"
Cohesion: 0.16
Nodes (4): V3, ArGeometry, PlaneEq, ArGeometryTest

### Community 40 - "Community 40"
Cohesion: 0.11
Nodes (4): Captation, CaptationWriter, SegmentedAppender, NdjsonAppender

### Community 41 - "Community 41"
Cohesion: 0.14
Nodes (6): Frames, GeoJsonFeatures, GeoJsonSeq, GeoJsonSeqWriter, ReadResult, GeoJsonExportTest

### Community 42 - "Community 42"
Cohesion: 0.13
Nodes (5): FrameYaw, Sample, FrameYawWindow, GyroHeading, FrameYawTest

### Community 43 - "Community 43"
Cohesion: 0.11
Nodes (16): SyncDisplay, Banner, Level, ERROR, OK, WAIT, Capture, CAPTURING (+8 more)

### Community 44 - "Community 44"
Cohesion: 0.12
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 45 - "Community 45"
Cohesion: 0.14
Nodes (5): CorrectedPoint, MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 46 - "Community 46"
Cohesion: 0.18
Nodes (12): DrawPanel(), DrawState, EditPanel, EDIT, MOVE, SelectedShape(), SelectedShapeBar(), ShapeMover() (+4 more)

### Community 47 - "Community 47"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 48 - "Community 48"
Cohesion: 0.16
Nodes (3): AddressHistory, SavedAddress, AddressHistoryTest

### Community 49 - "Community 49"
Cohesion: 0.11
Nodes (13): SiteRects, Handle, E, MOVE, N, NE, NW, S (+5 more)

### Community 51 - "Community 51"
Cohesion: 0.16
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 52 - "Community 52"
Cohesion: 0.22
Nodes (3): Calibrator, CalibrationTest, RebootOrderTest

### Community 53 - "Community 53"
Cohesion: 0.16
Nodes (8): OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 54 - "Community 54"
Cohesion: 0.18
Nodes (7): PlanarPose, Choice, Intrinsics, Pose, Sheet, TagTargets, Reading

### Community 55 - "Community 55"
Cohesion: 0.17
Nodes (5): Vec2, TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest

### Community 56 - "Community 56"
Cohesion: 0.12
Nodes (3): BoundedApproximater, SiteTileProvider, TileCachePolicy

### Community 57 - "Community 57"
Cohesion: 0.21
Nodes (4): downloadZone(), TileMath, ZoneDownload, BasemapsTest

### Community 58 - "Community 58"
Cohesion: 0.20
Nodes (3): LsCatalog, LsItem, LsText

### Community 59 - "Community 59"
Cohesion: 0.18
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 60 - "Community 60"
Cohesion: 0.22
Nodes (7): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents, Similarity2D

### Community 61 - "Community 61"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 62 - "Community 62"
Cohesion: 0.27
Nodes (17): MeshMsg, ClockInfo, Hello, Media, Ping, Pong, Sensors, SiteShare (+9 more)

### Community 63 - "Community 63"
Cohesion: 0.16
Nodes (4): aimState(), ArControls(), ArLabels(), ArReticle()

### Community 64 - "Community 64"
Cohesion: 0.16
Nodes (6): Sketch, PolygonTap, ADD, CLOSE, IGNORE, Etape2Test

### Community 65 - "Community 65"
Cohesion: 0.13
Nodes (7): azimuth_to_rotation(), convergence_deg(), fit_similarity(), local_to_lonlat(), Similarity, test_azimuth_reference_on_a_meridian(), test_convergence_and_rotation()

### Community 66 - "Community 66"
Cohesion: 0.16
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 67 - "Community 67"
Cohesion: 0.15
Nodes (10): cadastreTileSource(), OnlineTileSourceBase, tileSourceFor(), OnlineTileSourceBase, OnlineTileSourceBase, Basemap, ESRI, IGN_ORTHO (+2 more)

### Community 68 - "Community 68"
Cohesion: 0.18
Nodes (3): LsCatalogException, LsRecents, LsCatalogTest

### Community 69 - "Community 69"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 70 - "Community 70"
Cohesion: 0.25
Nodes (4): ControlPointCheck, Refusal, ControlPoint, FieldAnomaliesTest

### Community 71 - "Community 71"
Cohesion: 0.18
Nodes (6): LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED, CatalogTest

### Community 74 - "Community 74"
Cohesion: 0.18
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 76 - "Community 76"
Cohesion: 0.18
Nodes (4): Clock, TimeMath, TimeTest, Clock

### Community 77 - "Community 77"
Cohesion: 0.27
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 79 - "Community 79"
Cohesion: 0.21
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 80 - "Community 80"
Cohesion: 0.22
Nodes (5): PoseJumpPolicy, Action, CARRY, FLAG_ONLY, PoseJumpPolicyTest

### Community 81 - "Community 81"
Cohesion: 0.18
Nodes (9): SyncMethod, AUDIO_CHIRP, MANUAL_TAP, SyncRole, EMITTER, PARTICIPANT, RECEIVER, SyncReciprocity (+1 more)

### Community 82 - "Community 82"
Cohesion: 0.25
Nodes (4): TargetNetwork, TargetNetworks, LegacyTarget, Merge

### Community 84 - "Community 84"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 85 - "Community 85"
Cohesion: 0.22
Nodes (4): AudioSync, Heard, Round, LastRound

### Community 86 - "Community 86"
Cohesion: 0.33
Nodes (3): MapPrefs, OfflineZone, Outcome

### Community 87 - "Community 87"
Cohesion: 0.27
Nodes (5): TargetAdjust, Obs, Prior, Result, TargetAdjustTest

### Community 88 - "Community 88"
Cohesion: 0.29
Nodes (4): MasterMesh, MeshLog, SyncMeshScreenTest, SyncMeshTest

### Community 89 - "Community 89"
Cohesion: 0.22
Nodes (5): decodeCodes(), encodeCodes(), LsCatalogPicker(), LsQuickStore, persistedCodes()

### Community 90 - "Community 90"
Cohesion: 0.28
Nodes (3): Attachment, SurveyEdits, SurveyEditsTest

### Community 95 - "Community 95"
Cohesion: 0.33
Nodes (3): HeardChirp, SyncPrereq, SyncRoundTest

### Community 101 - "Community 101"
Cohesion: 0.22
Nodes (7): Tag36h11, rotX(), rotY(), rotZ(), shade(), Sheet, sheet()

### Community 105 - "Community 105"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 110 - "Community 110"
Cohesion: 0.22
Nodes (6): PositionStatus, Source, AR, GPS, MANUAL, NONE

### Community 112 - "Community 112"
Cohesion: 0.36
Nodes (3): OsmFeature, OsmSelection, Footprint

### Community 113 - "Community 113"
Cohesion: 0.36
Nodes (3): siteZoom(), ScaleZoom, ScaleZoomTest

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

### Community 122 - "Community 122"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 123 - "Community 123"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 130 - "Community 130"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 137 - "Community 137"
Cohesion: 0.50
Nodes (4): Clock, ALIGNED, ALIGNING, NOT_ALIGNED

### Community 139 - "Community 139"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

### Community 141 - "Community 141"
Cohesion: 0.67
Nodes (3): TapMode, ORIGIN, RECT

## Knowledge Gaps
- **157 isolated node(s):** `AboveFloor`, `Unqualified`, `Grazing`, `Miss`, `Grazing` (+152 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 669 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **104 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `V3` connect `Community 39` to `Community 32`, `Community 0`, `Community 2`, `Community 66`, `Community 4`, `Community 69`, `Community 101`, `Community 98`, `Community 83`, `Community 54`, `Community 23`, `Community 24`, `Community 60`, `Community 29`, `Community 63`?**
  _High betweenness centrality (0.063) - this node is a cross-community bridge._
- **What connects `AboveFloor`, `Unqualified`, `Grazing` to the rest of the system?**
  _157 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.055860805860805864 - nodes in this community are weakly interconnected._
- **Why does `Enu` connect `Community 34` to `Community 0`, `Community 1`, `Community 2`, `Community 3`, `Community 6`, `Community 7`, `Community 9`, `Community 10`, `Community 12`, `Community 14`, `Community 21`, `Community 23`, `Community 24`, `Community 25`, `Community 28`, `Community 29`, `Community 31`, `Community 41`, `Community 45`, `Community 46`, `Community 52`, `Community 60`, `Community 64`, `Community 73`, `Community 75`, `Community 78`, `Community 90`, `Community 91`, `Community 98`, `Community 102`, `Community 112`, `Community 121`?**
  _High betweenness centrality (0.061) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.041666666666666664 - nodes in this community are weakly interconnected._
- **Why does `Vec2` connect `Community 55` to `Community 0`, `Community 128`, `Community 3`, `Community 14`, `Community 21`, `Community 22`, `Community 24`, `Community 26`, `Community 28`, `Community 29`, `Community 31`, `Community 42`, `Community 52`, `Community 60`, `Community 70`, `Community 74`, `Community 80`, `Community 82`, `Community 87`, `Community 94`, `Community 98`, `Community 114`, `Community 120`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.05006839945280438 - nodes in this community are weakly interconnected._