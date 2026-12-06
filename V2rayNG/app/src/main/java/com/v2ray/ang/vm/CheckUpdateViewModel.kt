package com.v2ray.ang.vm

import android.app.Application
import android.net.Uri
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.CoreNativeManager
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.handler.LiteUpdateManager
import com.v2ray.ang.handler.LiteUpdatePolicy
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.UpdateCheckerManager
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CheckUpdateViewModel(application: Application) : BaseViewModel(application) {

    private val _checkPreRelease = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_CHECK_UPDATE_PRE_RELEASE, false)
    )
    val checkPreRelease: StateFlow<Boolean> = _checkPreRelease.asStateFlow()

    private val _updateResult = MutableStateFlow<CheckUpdateResult?>(null)
    val updateResult: StateFlow<CheckUpdateResult?> = _updateResult.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    val isLite = BuildConfig.APPLICATION_ID == LiteUpdateManager.PACKAGE
    private val _pendingInstall = MutableStateFlow<Uri?>(null)
    val pendingInstall: StateFlow<Uri?> = _pendingInstall.asStateFlow()

    fun clearPendingInstall() { _pendingInstall.value = null }

    fun downloadLiteUpdate(url: String) {
        if (!isLite || _isLoading.value) return
        launchLoading {
            try {
                _pendingInstall.value = LiteUpdateManager.downloadVerified(app, url)
                _showUpdateDialog.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: LiteUpdateManager.SigningMismatch) {
                toastError(R.string.lite_update_signer_mismatch)
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Lite APK verification or download failed", e)
                toastError(R.string.lite_update_download_failed)
            }
        }
    }

    val versionText: String by lazy {
        val libVersion = CoreNativeManager.getLibVersion()
        "v${BuildConfig.VERSION_NAME} ($libVersion)"
    }

    fun toggleCheckPreRelease(enabled: Boolean) {
        _checkPreRelease.value = enabled
        MmkvManager.encodeSettings(AppConfig.PREF_CHECK_UPDATE_PRE_RELEASE, enabled)
    }

    fun checkForUpdates() {
        if (_isLoading.value) return
        launchLoading {
            try {
                val result = UpdateCheckerManager.checkForUpdate(_checkPreRelease.value)
                if (result.hasUpdate) {
                    _updateResult.value = result
                    _showUpdateDialog.value = true
                } else if (result.error == LiteUpdatePolicy.NO_RELEASE) {
                    toast(R.string.lite_update_no_release)
                } else {
                    toastSuccess(R.string.update_already_latest_version)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to check for updates", e)
                toastError(R.string.toast_failure)
            }
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }
}
