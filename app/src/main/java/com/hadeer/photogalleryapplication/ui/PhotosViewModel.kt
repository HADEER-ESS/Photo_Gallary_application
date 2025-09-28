package com.hadeer.photogalleryapplication.ui

import android.app.Application
import android.graphics.Bitmap
import android.service.autofill.Transformation
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.map
import androidx.lifecycle.viewModelScope
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.hadeer.data.remote.AppDataBase
import com.hadeer.data.repoimpl.PhotoDao
import com.hadeer.domain.NetworkResponse
import com.hadeer.domain.entity.Photo
import com.hadeer.domain.entity.PhotoModel
import com.hadeer.domain.entity.toMap
import com.hadeer.domain.repo.PhotosRepo
import com.hadeer.domain.usecase.PhotoUseCase
import com.hadeer.photogalleryapplication.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

@HiltViewModel
class PhotosViewModel @Inject constructor(
    private val photoUseCase: PhotoUseCase,
    private val context :Application
): ViewModel() {
    private var currentState = PhotosState()
    private val _photosIntent = MutableSharedFlow<PhotosIntent>()
    val photosIntent = _photosIntent.asSharedFlow()

    private var viewModelJob = Job()
    override fun onCleared() {
        super.onCleared()
        viewModelJob.cancel()
    }

    fun getPhotosData(){
        viewModelScope.launch {
            currentState = currentState.copy(
                isLoading = true
            )
            _photosIntent.emit(
                PhotosIntent.Idle(currentState)
            )
            val response = photoUseCase.getPhotosData()
            when(response){
                is NetworkResponse.Success ->{
                    currentState = currentState.copy(
                        isLoading = false,
                        isSuccess = true,
                        photosData = response.body,
                    )
                    _photosIntent.emit(
                        PhotosIntent.Success(currentState)
                    )
                    response.body.forEach {item->
                        val photo = Photo(
                            id = item.id!!,
                            url = downloadAndSaveImage(item.url)!!,
                            alt = item.alt!!
                        )
                        insertPhotos(photo)
                    }
                }
                is NetworkResponse.ApiError -> {
                    currentState = currentState.copy(
                        isLoading = false,
                        isSuccess = false,
                        apiError = response.body
                    )
                    _photosIntent.emit(
                        PhotosIntent.Failed(currentState)
                    )
                }
                is NetworkResponse.UnknownError ->{
                    val storedData =   getDataFromCache()
                    if(storedData.isNotEmpty()){
                        currentState = currentState.copy(
                            isLoading = false,
                            isSuccess = false,
                            photosFromStorage = storedData,
                            apiError = response.error.message!!
                        )
                    }
                    else{
                        currentState = currentState.copy(
                            isLoading = false,
                            isSuccess = false,
                            apiError = response.error.message!!
                        )
                    }
                    _photosIntent.emit(
                        PhotosIntent.Failed(currentState)
                    )
                }
                is NetworkResponse.NetworkError ->{
                    currentState = currentState.copy(
                        isLoading = false,
                        isSuccess = false,
                        apiError = response.error.message!!,
                        photosFromStorage = getDataFromCache()
                    )
                    _photosIntent.emit(
                        PhotosIntent.NetworkFailed(currentState)
                    )
                }
            }
        }
    }

    private suspend fun getDataFromCache() : List<PhotoModel>{
         return withContext(Dispatchers.IO){
            photoUseCase.getCachedPhotos().awaitValue()
        }
    }

    private fun insertPhotos(photo : Photo){
        viewModelScope.launch {
//            AppDataBase.getInstance(context).photoDao.cachePhoto(photo)
            photoUseCase.addNewPhotoItemData(photo)
        }
    }

     private suspend fun downloadAndSaveImage(url: String?): String? = withContext(Dispatchers.IO){
        val bitmap = Glide.with(context)
            .asBitmap()
            .load(url)
            .submit()
            .get()

        val fileName = "img_${System.currentTimeMillis()}.jpg"
        val file = File(context.filesDir, fileName)

        FileOutputStream(file).use {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it)
        }

        return@withContext file.absolutePath // Save this in Room
    }

    private suspend fun <T> LiveData<T>.awaitValue():T{
        return withContext(Dispatchers.Main.immediate){
            suspendCancellableCoroutine { cont ->
                val observer = object : Observer<T>{
                    override fun onChanged(value: T) {
                        removeObserver(this)
                        if(!cont.isCompleted){
                            cont.resume(value)
                        }
                    }
                }
                observeForever(observer)
                cont.invokeOnCancellation {
                    removeObserver(observer)
                }
            }
        }
    }

}

