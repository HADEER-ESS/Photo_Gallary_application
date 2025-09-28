package com.hadeer.data.remote

import com.hadeer.domain.entity.Photo
import com.hadeer.domain.entity.PhotoResponse
import kotlinx.coroutines.Deferred
import retrofit2.Callback
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query


interface ApiService {
    @GET("curated")
    //Deferred is a Coroutine Job that return a result is the future
    //when use Deferred we don't need to add Suspend to function as we call [.await()]
    //method to get the actual result
    //Deferred not get HTTP CODE or ERROR body, only get BODY or THROWS

    //Response is used with (suspend) function [moder]
    //get CODE, BODY, ErrorBody, and isSuccessful methods to handle success and failer easily
    suspend fun getImages(@Query("page") pageNum:Int, @Query("per_page")perPage : Int):Response<PhotoResponse>
//    fun getImages(@Query("page") pageNum:Int, @Query("per_page")perPage : Int):Deferred<PhotoResponse>
}