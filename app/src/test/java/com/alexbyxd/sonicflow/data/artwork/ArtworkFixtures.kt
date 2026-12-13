package com.alexbyxd.sonicflow.data.artwork

/**
 * Representative response bodies captured from the two keyless public
 * artwork catalogues, kept as plain strings so the mapping tests never
 * touch the network.
 */
object ArtworkFixtures {

    /** Deezer `/search?q=` hit: the first track carries the album covers. */
    const val DEEZER_MATCH = """
        {
          "data": [
            {
              "id": 3135556,
              "readable": true,
              "title": "Harder, Better, Faster, Stronger",
              "title_short": "Harder, Better, Faster, Stronger",
              "link": "https://www.deezer.com/track/3135556",
              "duration": 224,
              "rank": 759085,
              "explicit_lyrics": false,
              "artist": {
                "id": 27,
                "name": "Daft Punk",
                "link": "https://www.deezer.com/artist/27",
                "tracklist": "https://api.deezer.com/artist/27/top?limit=50",
                "type": "artist"
              },
              "album": {
                "id": 302127,
                "title": "Discovery",
                "cover": "https://api.deezer.com/album/302127/image",
                "cover_small": "https://e-cdns-images.dzcdn.net/images/cover/2eda1198e9b8bdfd1bbd29e3c77a1b0c/56x56-000000-80-0-0.jpg",
                "cover_medium": "https://e-cdns-images.dzcdn.net/images/cover/2eda1198e9b8bdfd1bbd29e3c77a1b0c/250x250-000000-80-0-0.jpg",
                "cover_big": "https://e-cdns-images.dzcdn.net/images/cover/2eda1198e9b8bdfd1bbd29e3c77a1b0c/500x500-000000-80-0-0.jpg",
                "cover_xl": "https://e-cdns-images.dzcdn.net/images/cover/2eda1198e9b8bdfd1bbd29e3c77a1b0c/1000x1000-000000-80-0-0.jpg",
                "md5_image": "2eda1198e9b8bdfd1bbd29e3c77a1b0c",
                "tracklist": "https://api.deezer.com/album/302127/tracks",
                "type": "album"
              },
              "type": "track"
            }
          ],
          "total": 1,
          "next": "https://api.deezer.com/search?q=daft%20punk&index=25"
        }
    """

    /** Deezer answers a miss with an empty `data` array, still HTTP 200. */
    const val DEEZER_NO_MATCH = """{"data":[],"total":0}"""

    /** Deezer reports bad input / rate limiting as a `{"error": …}` body. */
    const val DEEZER_ERROR_BODY = """
        {"error":{"type":"Exception","message":"Quota limit exceeded","code":4}}
    """

    /** A hit whose album object is missing the cover fields entirely. */
    const val DEEZER_MATCH_WITHOUT_COVERS = """
        {"data":[{"id":1,"title":"Nowhere","album":{"id":2,"title":"Nothing"}}],"total":1}
    """

    /** iTunes Search API hit for `entity=album`. */
    const val ITUNES_MATCH = """
        {
          "resultCount": 1,
          "results": [
            {
              "wrapperType": "collection",
              "collectionType": "Album",
              "artistId": 5468295,
              "collectionId": 697194953,
              "artistName": "Daft Punk",
              "collectionName": "Discovery",
              "collectionCensoredName": "Discovery",
              "collectionViewUrl": "https://music.apple.com/us/album/discovery/697194953?uo=4",
              "artworkUrl60": "https://is1-ssl.mzstatic.com/image/thumb/Music124/v4/0f/1b/7c/0f1b7c8d-4c8e-9c0f-5b8e-2f9e8e5d1a1e/60x60bb.jpg",
              "artworkUrl100": "https://is1-ssl.mzstatic.com/image/thumb/Music124/v4/0f/1b/7c/0f1b7c8d-4c8e-9c0f-5b8e-2f9e8e5d1a1e/100x100bb.jpg",
              "collectionPrice": 9.99,
              "releaseDate": "2001-03-12T08:00:00Z",
              "collectionExplicitness": "notExplicit",
              "trackCount": 14,
              "country": "USA",
              "currency": "USD",
              "primaryGenreName": "Electronic"
            }
          ]
        }
    """

    /** iTunes answers a miss with `resultCount: 0`. */
    const val ITUNES_NO_MATCH = """{"resultCount":0,"results":[]}"""

    /** iTunes reports a rejected query in an `errorMessage` body. */
    const val ITUNES_ERROR_BODY = """
        {"errorMessage":"Invalid value(s) for key(s): [term]","queryParameters":{"term":"","entity":"album"}}
    """

    /** Neither catalogue is guaranteed to answer JSON: proxies return HTML. */
    const val HTML_ERROR_PAGE = "<html><head><title>502 Bad Gateway</title></head><body></body></html>"

    const val EMPTY_BODY = ""
}
