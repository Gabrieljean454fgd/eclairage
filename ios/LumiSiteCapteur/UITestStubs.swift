import Foundation
import LumiSiteCore

/// Réponses figées des services publics pour les parcours de test (`-uitest`) : mêmes données fictives que `fixtures/osm/`.
enum UITestStubs {
    static func response(for url: String) throws -> String {
        if url.contains("/map.json") { return mapSite }
        if url.contains("geocodage/reverse") { return ignSearch }
        if url.contains("geocodage/search") { return ignSearch }
        if url.contains("nominatim") { return "[]" }
        throw OsmHttpError(code: 404, body: "non simulé : \(url)")
    }

    private static let ignSearch = #"""
{
 "type": "FeatureCollection",
 "features": [
  {
   "type": "Feature",
   "geometry": {
    "type": "Point",
    "coordinates": [
     1.444,
     43.6045
    ]
   },
   "properties": {
    "label": "1 Rue Exemple 31000 Toulouse",
    "id": "31555_0001_00001",
    "city": "Toulouse",
    "district": "Capitole"
   }
  }
 ]
}
"""#

    private static let mapSite = #"""
{
 "version": "0.6",
 "generator": "fixture synthétique LumiSite",
 "elements": [
  {
   "type": "node",
   "id": 1,
   "lat": 43.6044,
   "lon": 1.4439
  },
  {
   "type": "node",
   "id": 2,
   "lat": 43.6044,
   "lon": 1.4441
  },
  {
   "type": "node",
   "id": 3,
   "lat": 43.6046,
   "lon": 1.4441
  },
  {
   "type": "node",
   "id": 4,
   "lat": 43.6046,
   "lon": 1.4439
  },
  {
   "type": "node",
   "id": 5,
   "lat": 43.605,
   "lon": 1.445
  },
  {
   "type": "node",
   "id": 6,
   "lat": 43.605,
   "lon": 1.4452
  },
  {
   "type": "node",
   "id": 7,
   "lat": 43.6052,
   "lon": 1.4452
  },
  {
   "type": "node",
   "id": 8,
   "lat": 43.6052,
   "lon": 1.445
  },
  {
   "type": "node",
   "id": 20,
   "lat": 43.6045,
   "lon": 1.4442,
   "tags": {
    "highway": "street_lamp"
   }
  },
  {
   "type": "node",
   "id": 21,
   "lat": 43.60445,
   "lon": 1.444,
   "tags": {
    "entrance": "main"
   }
  },
  {
   "type": "way",
   "id": 10,
   "nodes": [
    1,
    2,
    3,
    4,
    1
   ],
   "tags": {
    "building": "yes",
    "name": "Bâtiment A (fictif)"
   }
  },
  {
   "type": "way",
   "id": 11,
   "nodes": [
    5,
    6,
    7,
    8,
    5
   ],
   "tags": {
    "building": "commercial"
   }
  }
 ]
}
"""#
}
