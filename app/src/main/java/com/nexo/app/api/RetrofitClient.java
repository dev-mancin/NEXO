package com.nexo.app.api;

import android.content.Context;

import com.google.gson.JsonObject;
import com.nexo.app.config.Constants;
import com.nexo.app.config.SessionManager;
import com.nexo.app.models.AuthResponse;

import java.io.IOException;

import okhttp3.Authenticator;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Cliente único de Supabase. Añade apikey + Bearer a cada petición y, ante un 401,
 * renueva el access_token con el refresh_token y reintenta (el token dura ~1 h).
 */
public class RetrofitClient {
    private static SupabaseApi api;
    private static SessionManager session;
    private static final Object LOCK = new Object();

    public static void init(Context ctx) {
        session = new SessionManager(ctx);
    }

    public static SessionManager session() { return session; }

    public static SupabaseApi getApi() {
        if (api == null) {
            synchronized (LOCK) {
                if (api == null) {
                    HttpLoggingInterceptor log = new HttpLoggingInterceptor();
                    log.setLevel(HttpLoggingInterceptor.Level.NONE);

                    Interceptor headers = chain -> {
                        Request.Builder b = chain.request().newBuilder()
                                .header("apikey", Constants.SUPABASE_ANON_KEY)
                                .header("Accept", "application/json");
                        String token = session.getToken();
                        if (chain.request().header("Authorization") == null) {   // respeta uno explícito
                            b.header("Authorization", "Bearer " + (token != null ? token : Constants.SUPABASE_ANON_KEY));
                        }
                        String path = chain.request().url().encodedPath();
                        if (path.contains("/rest/v1/") && !chain.request().method().equals("GET")
                                && !path.contains("/rpc/")) {
                            b.header("Prefer", "return=minimal");
                        }
                        return chain.proceed(b.build());
                    };

                    Authenticator refresher = new Authenticator() {
                        @Override public Request authenticate(Route route, Response response) throws IOException {
                            if (response.request().url().encodedPath().contains("/auth/v1/")) return null;
                            if (responseCount(response) >= 2) return null;
                            synchronized (LOCK) {
                                String sent = response.request().header("Authorization");
                                String current = "Bearer " + session.getToken();
                                if (!current.equals(sent)) {                 // otro hilo ya renovó
                                    return response.request().newBuilder().header("Authorization", current).build();
                                }
                                String refresh = session.getRefreshToken();
                                if (refresh == null) return null;
                                JsonObject body = new JsonObject();
                                body.addProperty("refresh_token", refresh);
                                retrofit2.Response<AuthResponse> r = api.refresh(body).execute();
                                if (r.isSuccessful() && r.body() != null && r.body().accessToken != null) {
                                    session.saveTokens(r.body().accessToken, r.body().refreshToken, null);
                                    return response.request().newBuilder()
                                            .header("Authorization", "Bearer " + r.body().accessToken).build();
                                }
                                if (r.code() == 400 || r.code() == 401 || r.code() == 403) session.clear();
                                return null;
                            }
                        }
                    };

                    OkHttpClient client = new OkHttpClient.Builder()
                            .addInterceptor(headers)
                            .addInterceptor(log)
                            .authenticator(refresher)
                            .build();

                    api = new Retrofit.Builder()
                            .baseUrl(Constants.SUPABASE_URL)
                            .addConverterFactory(GsonConverterFactory.create())
                            .client(client)
                            .build()
                            .create(SupabaseApi.class);
                }
            }
        }
        return api;
    }

    private static int responseCount(Response r) {
        int n = 1;
        while ((r = r.priorResponse()) != null) n++;
        return n;
    }
}
