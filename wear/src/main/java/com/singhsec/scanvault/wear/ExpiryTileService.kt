package com.singhsec.scanvault.wear
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
class ExpiryTileService: TileService(){
 override fun onTileRequest(p:RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
  val layout=LayoutElementBuilders.Box.Builder().addContent(LayoutElementBuilders.Text.Builder().setText("FolioVault").build()).build()
  return Futures.immediateFuture(TileBuilders.Tile.Builder().setResourcesVersion("1").setTileTimeline(TileBuilders.Timeline.Builder().addTimelineEntry(TileBuilders.TimelineEntry.Builder().setLayout(LayoutElementBuilders.Layout.Builder().setRoot(layout).build()).build()).build()).build())
 }
 override fun onTileResourcesRequest(p:RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
  Futures.immediateFuture(ResourceBuilders.Resources.Builder().setVersion("1").build())
}
