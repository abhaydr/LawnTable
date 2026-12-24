package app.lawnchair.ui.preferences.data.liveinfo

import app.lawnchair.ui.preferences.data.liveinfo.model.LiveInformation

val liveInformationService: LiveInformationService = object : LiveInformationService {
    override suspend fun getLiveInformation(endpoint: String): LiveInformation? = null
}

suspend fun getLiveInformation(endpoint: String): LiveInformation? = null
