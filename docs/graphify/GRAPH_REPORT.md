# Graph Report - eclairage  (2027-01-02)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 3581 nodes · 10489 edges · 204 communities (97 shown, 107 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 115 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `11e0316a`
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
- Community 193
- Community 194

## God Nodes (most connected - your core abstractions)
1. `Enu` - 169 edges
2. `V3` - 130 edges
3. `Vec2` - 119 edges
4. `SessionEvent` - 98 edges
5. `LatLon` - 89 edges
6. `BBox` - 86 edges
7. `SurveyEvent` - 69 edges
8. `SessionScreen()` - 62 edges
9. `Stamp` - 61 edges
10. `NearbyMesh` - 57 edges

## Surprising Connections (you probably didn't know these)
- `Fix` --references--> `LatLon`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Platform.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `ExportResult` --references--> `SessionManifest`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Repository.kt → core/src/main/kotlin/app/lumisite/core/export/Export.kt
- `LiveState` --references--> `GpsFix`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `CalibMark` --references--> `Enu`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `ForcibleControlPoint` --references--> `PoseSample`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt

## Import Cycles
- None detected.

## Communities (204 total, 107 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.05
Nodes (31): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, FormatVersions, hex(), LoadedExport, SessionExporter (+23 more)

### Community 1 - "Community 1"
Cohesion: 0.06
Nodes (39): SensorRecorder, AimCue, CalibMark, ForcibleControlPoint, LiveState, CorrectedPoint, ImuCsv, CrsInfo (+31 more)

### Community 2 - "Community 2"
Cohesion: 0.05
Nodes (12): LastDetails, Preset, decodeCodes(), encodeCodes(), LsCatalogPicker(), LsQuickStore, persistedCodes(), MenuBox() (+4 more)

### Community 3 - "Community 3"
Cohesion: 0.08
Nodes (11): TrackingState, DEGRADED, INITIALIZING, LOST, STOPPED, TRACKING, UNAVAILABLE, Item (+3 more)

### Community 4 - "Community 4"
Cohesion: 0.05
Nodes (29): shapeLines(), arrowIcon(), dashedDot(), dot(), FingerPhase, CANCEL, DOWN, MOVE (+21 more)

### Community 5 - "Community 5"
Cohesion: 0.05
Nodes (21): Counts, Level, Room, PointNumbers, Parsed, SerialPlacement, Draft, Reason (+13 more)

### Community 6 - "Community 6"
Cohesion: 0.11
Nodes (10): Calibrator, PoseGeometry, Relocalizer, TrajectoryCorrector, Segment, Summary, PoseSample, CalibrationTest (+2 more)

### Community 7 - "Community 7"
Cohesion: 0.09
Nodes (8): Enu, ShapeEvent, ShapeStyle, ZoneEvent, EditHistory, Zones, ZoneEventTest, ZonesTest

### Community 8 - "Community 8"
Cohesion: 0.08
Nodes (8): AprilTagDetector, Detection, Gray, InventoryCsv, Photo, Row, AprilTagRealImagesTest, InventoryCsvTest

### Community 9 - "Community 9"
Cohesion: 0.09
Nodes (29): collect(), _lonlat(), osm_rings(), run(), azimuth_to_rotation(), convergence_deg(), fit_similarity(), l93_to_lonlat() (+21 more)

### Community 10 - "Community 10"
Cohesion: 0.07
Nodes (9): envelope(), HomeScreen(), setOrigin(), setRect(), setRects(), storageLabel(), TapMode, ORIGIN (+1 more)

### Community 11 - "Community 11"
Cohesion: 0.05
Nodes (21): MainActivity, Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro (+13 more)

### Community 12 - "Community 12"
Cohesion: 0.09
Nodes (10): Frames, GeoJsonFeatures, GeoJsonSeq, GeoJsonSeqWriter, LocalTangentPlane, ReadResult, DxfHint, SessionStopped (+2 more)

### Community 13 - "Community 13"
Cohesion: 0.08
Nodes (19): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+11 more)

### Community 14 - "Community 14"
Cohesion: 0.13
Nodes (36): exif_time(), _ifd(), read_exif(), _ascii(), _ifd(), iso(), jpeg(), _jpeg() (+28 more)

### Community 15 - "Community 15"
Cohesion: 0.14
Nodes (5): NearbyMesh, SimPeer, SlaveRecorder, UiState, VisitEnd

### Community 16 - "Community 16"
Cohesion: 0.09
Nodes (14): cadastreTileSource(), OnlineTileSourceBase, MapPrefs, OfflineZone, Outcome, SiteTileCache, tileSourceFor(), OnlineTileSourceBase (+6 more)

### Community 17 - "Community 17"
Cohesion: 0.11
Nodes (30): apply_validated(), _decide(), own(), score_photo(), apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract() (+22 more)

### Community 18 - "Community 18"
Cohesion: 0.09
Nodes (7): JumpWatch, Suspect, PoseJump, UndoStacks, JumpWatchTest, PoseJumpTest, UndoStacksTest

### Community 19 - "Community 19"
Cohesion: 0.09
Nodes (6): AddressHistory, SavedAddress, DragMove, ScreenProjection, AddressHistoryTest, DragMoveTest

### Community 20 - "Community 20"
Cohesion: 0.11
Nodes (5): OsmClient, Fetched, BBox, OsmSnapshot, Bboxes

### Community 21 - "Community 21"
Cohesion: 0.08
Nodes (12): SitePosition, Fix, aimState(), ArControls(), ArLabels(), ArReticle(), nearbyPermissions(), nearbyPermissionsGranted() (+4 more)

### Community 22 - "Community 22"
Cohesion: 0.10
Nodes (14): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), Pill() (+6 more)

### Community 23 - "Community 23"
Cohesion: 0.12
Nodes (12): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+4 more)

### Community 24 - "Community 24"
Cohesion: 0.09
Nodes (6): SurveyPositions, Resolved, Releves, Attachment, SurveyEvent, ResumeSessionTest

### Community 25 - "Community 25"
Cohesion: 0.17
Nodes (3): ControlPointPolicy, ControlPointPolicyPerteSuiviTest, ControlPointPolicyTest

### Community 26 - "Community 26"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 27 - "Community 27"
Cohesion: 0.12
Nodes (19): main(), _read_pairs(), _add_annotation(), _attr_values(), DxfOptions, DxfStats, _ensure_attdefs(), generate() (+11 more)

### Community 30 - "Community 30"
Cohesion: 0.17
Nodes (4): Repository, ExportResult, ReimportResult, Site

### Community 31 - "Community 31"
Cohesion: 0.11
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 32 - "Community 32"
Cohesion: 0.16
Nodes (4): V3, ArGeometry, PlaneEq, ArGeometryTest

### Community 33 - "Community 33"
Cohesion: 0.12
Nodes (16): photo_hyperlinks(), to_dwg(), apply_clocks(), apply_decisions(), _file_ref(), link(), links_for_dxf(), load_session() (+8 more)

### Community 34 - "Community 34"
Cohesion: 0.10
Nodes (12): drawLsGlyph(), LsSymbol(), lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line (+4 more)

### Community 35 - "Community 35"
Cohesion: 0.14
Nodes (8): PlanPlacement, PlanTwoPointCalibration, Outcome, Done, Next, Rejected, PlanPlacementTest, PlanTwoPointCalibrationTest

### Community 36 - "Community 36"
Cohesion: 0.11
Nodes (8): GnssClassifier, GnssObservation, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds, SolverSettings

### Community 37 - "Community 37"
Cohesion: 0.10
Nodes (5): BootInfo, DeviceName, Ids, LocationListener, SettingsScreen()

### Community 38 - "Community 38"
Cohesion: 0.14
Nodes (5): FrameYaw, Sample, FrameYawWindow, GyroHeading, FrameYawTest

### Community 39 - "Community 39"
Cohesion: 0.16
Nodes (6): Similarity2D, Vec2, TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest

### Community 40 - "Community 40"
Cohesion: 0.10
Nodes (12): PositionStatus, Source, AR, GPS, MANUAL, NONE, Sketch, PolygonTap (+4 more)

### Community 41 - "Community 41"
Cohesion: 0.14
Nodes (6): SiteTarget, TargetNetwork, TargetNetworks, LegacyTarget, Merge, ShareBuildTest

### Community 42 - "Community 42"
Cohesion: 0.13
Nodes (12): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, ControlPointCheck, Refusal (+4 more)

### Community 43 - "Community 43"
Cohesion: 0.10
Nodes (9): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+1 more)

### Community 44 - "Community 44"
Cohesion: 0.17
Nodes (5): downloadZone(), TileCachePolicy, TileMath, ZoneDownload, BasemapsTest

### Community 46 - "Community 46"
Cohesion: 0.16
Nodes (8): OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 48 - "Community 48"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 49 - "Community 49"
Cohesion: 0.14
Nodes (13): SynchroPeerCard(), SyncDisplay, Banner, Level, ERROR, OK, WAIT, Link (+5 more)

### Community 50 - "Community 50"
Cohesion: 0.09
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 51 - "Community 51"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 52 - "Community 52"
Cohesion: 0.15
Nodes (4): MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 53 - "Community 53"
Cohesion: 0.25
Nodes (3): IdFrame, Decoded, SyncAcousticTest

### Community 55 - "Community 55"
Cohesion: 0.12
Nodes (4): BoundedApproximater, MapCameraStore, Cam, SiteTileProvider

### Community 56 - "Community 56"
Cohesion: 0.21
Nodes (8): BigTool(), DrawPanel(), DrawState, SelectedShape(), SelectedShapeBar(), shapePoints(), SmallTool(), StyleSheet()

### Community 58 - "Community 58"
Cohesion: 0.19
Nodes (3): LsCatalog, LsItem, LsText

### Community 59 - "Community 59"
Cohesion: 0.19
Nodes (7): PlanarPose, Choice, Intrinsics, Pose, Sheet, TagTargets, Reading

### Community 60 - "Community 60"
Cohesion: 0.19
Nodes (6): SupportFromTilt, Support, MUR, PLAFOND, SOL, SupportFromTiltTest

### Community 61 - "Community 61"
Cohesion: 0.17
Nodes (4): OsmFeature, OsmSelection, Footprint, SiteRectsTest

### Community 63 - "Community 63"
Cohesion: 0.19
Nodes (3): ArMeasure, ArSymbols, ArDonneesTest

### Community 64 - "Community 64"
Cohesion: 0.20
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 65 - "Community 65"
Cohesion: 0.25
Nodes (18): MeshMsg, ClockInfo, Hello, Media, Ping, Pong, Sensors, SiteShare (+10 more)

### Community 66 - "Community 66"
Cohesion: 0.11
Nodes (5): AndroidClock, LocationListener, rememberMeshNowNs(), Clock, Clock

### Community 67 - "Community 67"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 68 - "Community 68"
Cohesion: 0.20
Nodes (8): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, MasterMesh, MeshLog, SyncMeshScreenTest, SyncMeshTest

### Community 69 - "Community 69"
Cohesion: 0.11
Nodes (10): BarItem(), Tool, ANNOTATION, COMMENT, LINE, PLACE, POLYGON, SELECT (+2 more)

### Community 70 - "Community 70"
Cohesion: 0.22
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 71 - "Community 71"
Cohesion: 0.18
Nodes (3): LsCatalogException, LsRecents, LsCatalogTest

### Community 72 - "Community 72"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 74 - "Community 74"
Cohesion: 0.22
Nodes (8): ChirpDetection, ChirpDetector, DeviceSyncLog, MultiChirp, Heard, SyncEstimator, SyncPairEstimate, SyncTest

### Community 75 - "Community 75"
Cohesion: 0.24
Nodes (8): alias_map(), _find_root(), load_package(), normalise(), Package, read_geojsonl(), sha256(), _root_dir()

### Community 76 - "Community 76"
Cohesion: 0.18
Nodes (6): LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED, CatalogTest

### Community 78 - "Community 78"
Cohesion: 0.24
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 79 - "Community 79"
Cohesion: 0.18
Nodes (4): ControlPointFeatures, Repere, rd(), Angles

### Community 82 - "Community 82"
Cohesion: 0.22
Nodes (5): PoseJumpPolicy, Action, CARRY, FLAG_ONLY, PoseJumpPolicyTest

### Community 83 - "Community 83"
Cohesion: 0.21
Nodes (3): AudioSync, DeviceInfo, LastRound

### Community 85 - "Community 85"
Cohesion: 0.21
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 86 - "Community 86"
Cohesion: 0.18
Nodes (9): SyncMethod, AUDIO_CHIRP, MANUAL_TAP, SyncRole, EMITTER, PARTICIPANT, RECEIVER, SyncReciprocity (+1 more)

### Community 87 - "Community 87"
Cohesion: 0.16
Nodes (12): SiteRects, Handle, E, MOVE, N, NE, NW, S (+4 more)

### Community 88 - "Community 88"
Cohesion: 0.28
Nodes (5): TargetAdjust, Obs, Prior, Result, TargetAdjustTest

### Community 89 - "Community 89"
Cohesion: 0.18
Nodes (9): Capture, CAPTURING, IDLE, STOPPED, ClockAlign, ClockSample, Frame, NOT_SHARED (+1 more)

### Community 91 - "Community 91"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 94 - "Community 94"
Cohesion: 0.25
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 95 - "Community 95"
Cohesion: 0.19
Nodes (5): SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE, Notice

### Community 96 - "Community 96"
Cohesion: 0.29
Nodes (6): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents

### Community 97 - "Community 97"
Cohesion: 0.29
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 99 - "Community 99"
Cohesion: 0.32
Nodes (4): HeardChirp, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 103 - "Community 103"
Cohesion: 0.29
Nodes (4): ArPlaneDiagnose, PlaneDesc, Stats, ArPlaneDiagnoseTest

### Community 105 - "Community 105"
Cohesion: 0.29
Nodes (8): SynchroBanner(), SynchroJournal(), MasterPanel(), Prerequisites(), SceneActive(), SlavePanel(), SynchroExportBar(), SyncScreen()

### Community 106 - "Community 106"
Cohesion: 0.22
Nodes (7): Tag36h11, rotX(), rotY(), rotZ(), shade(), Sheet, sheet()

### Community 111 - "Community 111"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 114 - "Community 114"
Cohesion: 0.36
Nodes (3): siteZoom(), ScaleZoom, ScaleZoomTest

### Community 120 - "Community 120"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 121 - "Community 121"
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

### Community 133 - "Community 133"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 140 - "Community 140"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

### Community 142 - "Community 142"
Cohesion: 0.67
Nodes (3): EditPanel, EDIT, MOVE

## Knowledge Gaps
- **157 isolated node(s):** `Home`, `NewSite`, `Settings`, `Synchro`, `Grazing` (+152 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 675 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **107 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Enu` connect `Community 7` to `Community 0`, `Community 1`, `Community 2`, `Community 3`, `Community 4`, `Community 6`, `Community 8`, `Community 12`, `Community 19`, `Community 22`, `Community 23`, `Community 24`, `Community 25`, `Community 26`, `Community 35`, `Community 39`, `Community 40`, `Community 52`, `Community 56`, `Community 61`, `Community 63`, `Community 73`, `Community 79`, `Community 81`, `Community 84`, `Community 88`, `Community 92`, `Community 98`, `Community 107`, `Community 123`?**
  _High betweenness centrality (0.076) - this node is a cross-community bridge._
- **What connects `Home`, `NewSite`, `Settings` to the rest of the system?**
  _157 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.047107438016528926 - nodes in this community are weakly interconnected._
- **Why does `V3` connect `Community 32` to `Community 96`, `Community 1`, `Community 3`, `Community 6`, `Community 72`, `Community 106`, `Community 60`, `Community 80`, `Community 50`, `Community 51`, `Community 21`, `Community 85`, `Community 23`, `Community 24`, `Community 59`, `Community 92`, `Community 63`?**
  _High betweenness centrality (0.071) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.06464646464646465 - nodes in this community are weakly interconnected._
- **Why does `BBox` connect `Community 20` to `Community 1`, `Community 3`, `Community 4`, `Community 137`, `Community 10`, `Community 16`, `Community 30`, `Community 36`, `Community 40`, `Community 41`, `Community 43`, `Community 44`, `Community 46`, `Community 55`, `Community 61`, `Community 63`, `Community 78`, `Community 87`, `Community 96`, `Community 97`, `Community 100`, `Community 101`?**
  _High betweenness centrality (0.059) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.04579630895420369 - nodes in this community are weakly interconnected._