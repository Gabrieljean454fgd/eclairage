# Graph Report - eclairage  (2026-12-15)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3396 nodes · 9993 edges · 195 communities (92 shown, 103 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 113 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `5a0f4ce3`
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
- Community 69
- Community 70
- Community 71
- Community 72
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
- Community 182
- Community 183
- Community 184
- Community 185

## God Nodes (most connected - your core abstractions)
1. `Enu` - 168 edges
2. `V3` - 130 edges
3. `Vec2` - 113 edges
4. `SessionEvent` - 95 edges
5. `LatLon` - 81 edges
6. `BBox` - 79 edges
7. `SurveyEvent` - 66 edges
8. `SessionScreen()` - 63 edges
9. `Stamp` - 61 edges
10. `NearbyMesh` - 57 edges

## Surprising Connections (you probably didn't know these)
- `ExportResult` --references--> `SessionManifest`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Repository.kt → core/src/main/kotlin/app/lumisite/core/export/Export.kt
- `CalibMark` --references--> `Enu`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `LiveState` --references--> `Enu`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `DrawPanel()` --references--> `Enu`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/ui/DrawTools.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `ShapeMover()` --references--> `Enu`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/ui/DrawTools.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt

## Import Cycles
- None detected.

## Communities (195 total, 103 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.07
Nodes (24): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, FormatVersions, hex(), LoadedExport, SessionExporter (+16 more)

### Community 1 - "Community 1"
Cohesion: 0.12
Nodes (23): Calibrator, Relocalizer, Enu, CalibrationEvent, ControlPointEvent, ControlPointRemoved, LocalObservation, ReferencePoint (+15 more)

### Community 2 - "Community 2"
Cohesion: 0.05
Nodes (6): HomeScreen(), storageLabel(), TapMode, ORIGIN, RECT, ToolIcons

### Community 3 - "Community 3"
Cohesion: 0.04
Nodes (21): MainActivity, Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro (+13 more)

### Community 4 - "Community 4"
Cohesion: 0.09
Nodes (14): PoseGeometry, TrajectoryCorrector, Segment, Summary, SurveyPositions, Resolved, ControlPointFeatures, Repere (+6 more)

### Community 5 - "Community 5"
Cohesion: 0.07
Nodes (11): Frames, SessionEvent, ShapeEvent, ShapeStyle, ZoneEvent, ControlPointPolicy, UndoPolicy, EditHistory (+3 more)

### Community 6 - "Community 6"
Cohesion: 0.06
Nodes (3): Streams, Format01CompatTest, LongExportMemoryTest

### Community 7 - "Community 7"
Cohesion: 0.07
Nodes (17): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+9 more)

### Community 8 - "Community 8"
Cohesion: 0.07
Nodes (17): cadastreTileSource(), OnlineTileSourceBase, MapCameraStore, Cam, MapPrefs, OfflineZone, Outcome, SiteTileCache (+9 more)

### Community 9 - "Community 9"
Cohesion: 0.11
Nodes (6): SiteTarget, TargetNetwork, TargetNetworks, LegacyTarget, Merge, TargetNetworkTest

### Community 10 - "Community 10"
Cohesion: 0.08
Nodes (24): BarItem(), BigTool(), DrawPanel(), DrawState, EditPanel, EDIT, MOVE, LastDetails (+16 more)

### Community 11 - "Community 11"
Cohesion: 0.09
Nodes (29): collect(), _lonlat(), osm_rings(), run(), azimuth_to_rotation(), convergence_deg(), fit_similarity(), l93_to_lonlat() (+21 more)

### Community 12 - "Community 12"
Cohesion: 0.10
Nodes (7): RecentZone, Repository, ExportResult, ReimportResult, ExportNames, Site, ExportNamesTest

### Community 13 - "Community 13"
Cohesion: 0.08
Nodes (31): AimCue, CalibMark, ForcibleControlPoint, LiveState, CrsInfo, Attachment, AudioDetection, CalibrationMethod (+23 more)

### Community 14 - "Community 14"
Cohesion: 0.08
Nodes (19): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+11 more)

### Community 15 - "Community 15"
Cohesion: 0.09
Nodes (21): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+13 more)

### Community 16 - "Community 16"
Cohesion: 0.13
Nodes (36): apply_decisions(), exif_time(), validation_proposals(), _ascii(), _ifd(), iso(), jpeg(), _jpeg() (+28 more)

### Community 17 - "Community 17"
Cohesion: 0.10
Nodes (9): OsmClient, Fetched, envelope(), setOrigin(), setRect(), setRects(), BBox, OsmSnapshot (+1 more)

### Community 18 - "Community 18"
Cohesion: 0.12
Nodes (29): apply_validated(), _decide(), score_photo(), apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract(), families_in() (+21 more)

### Community 19 - "Community 19"
Cohesion: 0.09
Nodes (22): Fix, MapArrow, MapContent, MapLayers, MapLine, MapPoint, LatLon, Wgs84 (+14 more)

### Community 20 - "Community 20"
Cohesion: 0.08
Nodes (15): PositionStatus, Source, AR, GPS, MANUAL, NONE, OsmFeature, OsmSelection (+7 more)

### Community 21 - "Community 21"
Cohesion: 0.09
Nodes (10): Captation, CaptationWriter, GpsFix, GpsStatusSample, Clock, Stamp, StampFactory, TimeMath (+2 more)

### Community 22 - "Community 22"
Cohesion: 0.06
Nodes (5): SensorRecorder, DeviceInfo, EndpointDiscoveryCallback, SensorEventListener, VisitEnd

### Community 23 - "Community 23"
Cohesion: 0.12
Nodes (8): V3, ArGeometry, PlaneEq, ArMeasure, rotX(), rotY(), rotZ(), ArGeometryTest

### Community 24 - "Community 24"
Cohesion: 0.13
Nodes (5): CatalogStore, LsCatalog, LsCatalogException, LsItem, LsText

### Community 25 - "Community 25"
Cohesion: 0.18
Nodes (3): NearbyMesh, SimPeer, UiState

### Community 26 - "Community 26"
Cohesion: 0.13
Nodes (10): CalibrationSolver, GnssClassifier, GnssObservation, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds (+2 more)

### Community 27 - "Community 27"
Cohesion: 0.12
Nodes (12): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+4 more)

### Community 28 - "Community 28"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 29 - "Community 29"
Cohesion: 0.13
Nodes (7): Similarity2D, Vec2, TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest, RecalageMultiPointTest

### Community 31 - "Community 31"
Cohesion: 0.12
Nodes (16): _find_root(), apply_clocks(), _file_ref(), _ifd(), link(), own(), load_session(), main() (+8 more)

### Community 32 - "Community 32"
Cohesion: 0.10
Nodes (12): aimState(), ArControls(), ArLabels(), ArReticle(), nearbyPermissions(), nearbyPermissionsGranted(), nearbyRadioPermissions(), rememberMeshNowNs() (+4 more)

### Community 33 - "Community 33"
Cohesion: 0.12
Nodes (19): main(), _read_pairs(), _add_annotation(), _attr_values(), DxfOptions, DxfStats, _ensure_attdefs(), generate() (+11 more)

### Community 34 - "Community 34"
Cohesion: 0.13
Nodes (5): FrameYaw, Sample, FrameYawWindow, GyroHeading, FrameYawTest

### Community 35 - "Community 35"
Cohesion: 0.09
Nodes (6): BootInfo, DeviceName, Ids, SitePosition, LocationListener, SettingsScreen()

### Community 36 - "Community 36"
Cohesion: 0.15
Nodes (6): GeoJsonFeatures, GeoJsonSeq, GeoJsonSeqWriter, ReadResult, SessionStopped, GeoJsonExportTest

### Community 39 - "Community 39"
Cohesion: 0.07
Nodes (7): FingerPhase, CANCEL, DOWN, MOVE, UP, LayerGroup, MapListener

### Community 40 - "Community 40"
Cohesion: 0.11
Nodes (12): drawLsGlyph(), LsSymbol(), lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line (+4 more)

### Community 41 - "Community 41"
Cohesion: 0.14
Nodes (4): AprilTagDetector, Detection, Gray, AprilTagRealImagesTest

### Community 42 - "Community 42"
Cohesion: 0.12
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 43 - "Community 43"
Cohesion: 0.20
Nodes (7): Chirp, ChirpDetection, IdFrame, Decoded, MultiChirp, Heard, SyncAcousticTest

### Community 44 - "Community 44"
Cohesion: 0.12
Nodes (14): SynchroBanner(), SynchroPeerCard(), SyncDisplay, Banner, Level, ERROR, OK, WAIT (+6 more)

### Community 45 - "Community 45"
Cohesion: 0.14
Nodes (5): CorrectedPoint, MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 46 - "Community 46"
Cohesion: 0.16
Nodes (3): AddressHistory, SavedAddress, AddressHistoryTest

### Community 49 - "Community 49"
Cohesion: 0.11
Nodes (12): arrowIcon(), dashedDot(), dot(), Gesture, gp(), MapAnchored, noteIcon(), OsmMap() (+4 more)

### Community 51 - "Community 51"
Cohesion: 0.19
Nodes (5): ControlPointCheck, Refusal, ControlPoint, ControlPointMismatchTest, FieldAnomaliesTest

### Community 52 - "Community 52"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 53 - "Community 53"
Cohesion: 0.12
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 54 - "Community 54"
Cohesion: 0.18
Nodes (7): PlanarPose, Choice, Intrinsics, Pose, Sheet, TagTargets, Reading

### Community 55 - "Community 55"
Cohesion: 0.19
Nodes (6): SupportFromTilt, Support, MUR, PLAFOND, SOL, SupportFromTiltTest

### Community 56 - "Community 56"
Cohesion: 0.17
Nodes (8): OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 58 - "Community 58"
Cohesion: 0.12
Nodes (3): BoundedApproximater, SiteTileProvider, TileCachePolicy

### Community 59 - "Community 59"
Cohesion: 0.21
Nodes (4): downloadZone(), TileMath, ZoneDownload, BasemapsTest

### Community 60 - "Community 60"
Cohesion: 0.14
Nodes (3): DragMove, ScreenProjection, DragMoveTest

### Community 62 - "Community 62"
Cohesion: 0.20
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 63 - "Community 63"
Cohesion: 0.18
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 64 - "Community 64"
Cohesion: 0.15
Nodes (4): decodeCodes(), encodeCodes(), LsQuickStore, persistedCodes()

### Community 66 - "Community 66"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 67 - "Community 67"
Cohesion: 0.15
Nodes (9): photo_hyperlinks(), to_dwg(), alias_map(), load_package(), normalise(), Package, read_geojsonl(), sha256() (+1 more)

### Community 69 - "Community 69"
Cohesion: 0.22
Nodes (4): HeardChirp, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 70 - "Community 70"
Cohesion: 0.16
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 71 - "Community 71"
Cohesion: 0.18
Nodes (6): MenuBox(), MenuItem(), ObjectMapMenu(), QuickAddMenu(), ShapeTextDialog(), Details

### Community 72 - "Community 72"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 74 - "Community 74"
Cohesion: 0.18
Nodes (6): LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED, CatalogTest

### Community 77 - "Community 77"
Cohesion: 0.32
Nodes (15): MeshMsg, ClockInfo, Hello, Media, Ping, Pong, Sensors, StartCapture (+7 more)

### Community 78 - "Community 78"
Cohesion: 0.26
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 79 - "Community 79"
Cohesion: 0.19
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 80 - "Community 80"
Cohesion: 0.17
Nodes (10): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, ClockAlign, ClockSample, Frame, NOT_SHARED (+2 more)

### Community 82 - "Community 82"
Cohesion: 0.25
Nodes (4): MasterMesh, MeshLog, SyncMeshScreenTest, SyncMeshTest

### Community 84 - "Community 84"
Cohesion: 0.28
Nodes (5): ChirpDetector, DeviceSyncLog, SyncEstimator, SyncPairEstimate, SyncTest

### Community 86 - "Community 86"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 88 - "Community 88"
Cohesion: 0.29
Nodes (6): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents

### Community 89 - "Community 89"
Cohesion: 0.27
Nodes (5): TargetAdjust, Obs, Prior, Result, TargetAdjustTest

### Community 90 - "Community 90"
Cohesion: 0.25
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 92 - "Community 92"
Cohesion: 0.19
Nodes (5): Tag36h11, shade(), Sheet, sheet(), SyncTimingTest

### Community 93 - "Community 93"
Cohesion: 0.29
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 97 - "Community 97"
Cohesion: 0.30
Nodes (3): JumpWatch, Suspect, JumpWatchTest

### Community 101 - "Community 101"
Cohesion: 0.22
Nodes (5): SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE, Notice

### Community 104 - "Community 104"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 107 - "Community 107"
Cohesion: 0.36
Nodes (3): siteZoom(), ScaleZoom, ScaleZoomTest

### Community 111 - "Community 111"
Cohesion: 0.39
Nodes (4): Counts, Level, Room, CountsTest

### Community 112 - "Community 112"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 113 - "Community 113"
Cohesion: 0.22
Nodes (9): publier_sans_maestro, on, push, workflow_dispatch, default, description, type, branches (+1 more)

### Community 114 - "Community 114"
Cohesion: 0.25
Nodes (8): Mode, CALIBRATE, DRAW, EXPORT, NONE, RELOCALIZE, SURVEY, SYNC

### Community 116 - "Community 116"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 117 - "Community 117"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 119 - "Community 119"
Cohesion: 0.52
Nodes (6): MasterPanel(), Prerequisites(), SceneActive(), SlavePanel(), SynchroExportBar(), SyncScreen()

### Community 123 - "Community 123"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 127 - "Community 127"
Cohesion: 0.40
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 129 - "Community 129"
Cohesion: 0.67
Nodes (3): ArPlaneDiagnose, PlaneDesc, Stats

### Community 131 - "Community 131"
Cohesion: 0.50
Nodes (4): Capture, CAPTURING, IDLE, STOPPED

### Community 133 - "Community 133"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

## Knowledge Gaps
- **151 isolated node(s):** `Grazing`, `Miss`, `Grazing`, `NoTarget`, `ToComplete` (+146 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 659 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **103 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `V3` connect `Community 23` to `Community 32`, `Community 65`, `Community 1`, `Community 68`, `Community 4`, `Community 70`, `Community 72`, `Community 13`, `Community 52`, `Community 30`, `Community 54`, `Community 55`, `Community 88`, `Community 85`, `Community 27`, `Community 92`, `Community 94`, `Community 127`?**
  _High betweenness centrality (0.071) - this node is a cross-community bridge._
- **What connects `Grazing`, `Miss`, `Grazing` to the rest of the system?**
  _151 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.06549051055867415 - nodes in this community are weakly interconnected._
- **Why does `Enu` connect `Community 1` to `Community 0`, `Community 2`, `Community 4`, `Community 5`, `Community 6`, `Community 7`, `Community 10`, `Community 13`, `Community 15`, `Community 17`, `Community 19`, `Community 20`, `Community 27`, `Community 28`, `Community 29`, `Community 30`, `Community 36`, `Community 37`, `Community 38`, `Community 45`, `Community 50`, `Community 60`, `Community 65`, `Community 73`, `Community 81`, `Community 88`, `Community 94`, `Community 99`?**
  _High betweenness centrality (0.069) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.11670020120724346 - nodes in this community are weakly interconnected._
- **Why does `LatLon` connect `Community 19` to `Community 1`, `Community 2`, `Community 4`, `Community 5`, `Community 6`, `Community 12`, `Community 13`, `Community 15`, `Community 17`, `Community 20`, `Community 29`, `Community 30`, `Community 35`, `Community 39`, `Community 45`, `Community 46`, `Community 49`, `Community 56`, `Community 59`, `Community 60`, `Community 73`, `Community 88`, `Community 93`, `Community 99`?**
  _High betweenness centrality (0.052) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.05096153846153846 - nodes in this community are weakly interconnected._