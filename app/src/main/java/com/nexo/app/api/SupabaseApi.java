package com.nexo.app.api;

import com.google.gson.JsonObject;
import com.nexo.app.models.AuthRequest;
import com.nexo.app.models.AuthResponse;
import com.nexo.app.models.Categoria;
import com.nexo.app.models.Perfil;
import com.nexo.app.models.Producto;
import com.nexo.app.models.Resumen;
import com.nexo.app.models.Venta;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Query;

/** apikey y Authorization los agrega ApiClient. Los filtros PostgREST se pasan como "eq.valor". */
public interface SupabaseApi {

    // ---- Auth ----
    @POST("auth/v1/token?grant_type=password")
    Call<AuthResponse> login(@Body AuthRequest body);

    /** Registro: body {email, password, data:{nombre}}. Supabase envía el correo de confirmación. */
    @POST("auth/v1/signup")
    Call<JsonObject> signup(@Body JsonObject body);

    /**
     * Envía el correo de recuperación. redirect_to (nexo://reset) hace que el enlace abra la app.
     * Siempre responde 200 (no revela si el correo existe).
     */
    @POST("auth/v1/recover")
    Call<JsonObject> recover(@Query("redirect_to") String redirectTo, @Body JsonObject body);

    /** Cambia la contraseña del usuario dueño del bearer indicado. */
    @retrofit2.http.PUT("auth/v1/user")
    Call<JsonObject> updateUser(@Header("Authorization") String bearer, @Body JsonObject body);

    @POST("auth/v1/token?grant_type=refresh_token")
    Call<AuthResponse> refresh(@Body JsonObject body);

    // ---- Perfiles / roles ----
    @GET("rest/v1/perfiles")
    Call<List<Perfil>> perfiles(@Query("id") String idFilter, @Query("order") String order);

    @PATCH("rest/v1/perfiles")
    Call<Void> actualizarPerfil(@Query("id") String idFilter, @Body JsonObject cambios);

    // ---- Categorías ----
    @GET("rest/v1/categorias?select=id,nombre")
    Call<List<Categoria>> categorias(@Query("order") String order);

    @POST("rest/v1/categorias")
    Call<Void> crearCategoria(@Body Categoria c);

    @PATCH("rest/v1/categorias")
    Call<Void> editarCategoria(@Query("id") String idFilter, @Body JsonObject cambios);

    @DELETE("rest/v1/categorias")
    Call<Void> eliminarCategoria(@Query("id") String idFilter);

    // ---- Productos ----
    @GET("rest/v1/productos?select=*")
    Call<List<Producto>> productos(@Query("activo") String activoFilter, @Query("order") String order);

    @POST("rest/v1/productos")
    Call<Void> crearProducto(@Body Producto p);

    @PATCH("rest/v1/productos")
    Call<Void> editarProducto(@Query("id") String idFilter, @Body JsonObject cambios);

    @DELETE("rest/v1/productos")
    Call<Void> eliminarProducto(@Query("id") String idFilter);

    // ---- Ventas ----
    @POST("rest/v1/rpc/registrar_venta")
    Call<String> registrarVenta(@Body JsonObject body);

    /** body: {p_producto, p_cantidad, p_nota}. Devuelve el stock resultante. */
    @POST("rest/v1/rpc/reponer_stock")
    Call<Integer> reponerStock(@Body JsonObject body);

    /** body: {p_venta, p_motivo}. Devuelve el stock y marca la venta como anulada. */
    @POST("rest/v1/rpc/anular_venta")
    Call<Void> anularVenta(@Body JsonObject body);

    @GET("rest/v1/movimientos_inventario?select=*,perfiles(nombre)&order=creado_en.desc&limit=300")
    Call<List<com.nexo.app.models.Movimiento>> movimientos(@Query("tipo") String tipoFilter);

    /** Para exportar: todas las ventas con su detalle (hasta 5000). */
    @GET("rest/v1/ventas?select=*,venta_items(nombre,cantidad,precio_unitario,costo_unitario,subtotal),perfiles!vendedor_id(nombre)&order=creado_en.desc&limit=5000")
    Call<List<Venta>> ventasExport();

    @GET("rest/v1/movimientos_inventario?select=*,perfiles(nombre)&order=creado_en.desc&limit=5000")
    Call<List<com.nexo.app.models.Movimiento>> movimientosExport();

    // ---- Gastos (solo administrador) ----
    @GET("rest/v1/gastos?select=*&order=fecha.desc,creado_en.desc&limit=1000")
    Call<List<com.nexo.app.models.Gasto>> gastos();

    @POST("rest/v1/gastos")
    Call<Void> crearGasto(@Body com.nexo.app.models.Gasto g);

    @DELETE("rest/v1/gastos")
    Call<Void> eliminarGasto(@Query("id") String idFilter);

    /** Lectura genérica (copia de seguridad): ruta relativa con su consulta PostgREST. */
    @GET
    Call<com.google.gson.JsonArray> tabla(@retrofit2.http.Url String rutaConConsulta);

    @POST("rest/v1/rpc/resumen_dashboard")
    Call<Resumen> resumen(@Body JsonObject vacio);

    @GET("rest/v1/ventas?select=*,venta_items(nombre,cantidad,precio_unitario,subtotal),perfiles!vendedor_id(nombre)&order=creado_en.desc&limit=200")
    Call<List<Venta>> ventas(@Query("creado_en") String desdeFilter);

    // ---- Genéricos (multi-negocio): RPC y REST con ruta relativa ----
    /** Llama una función: "rest/v1/rpc/nombre". Devuelve null si la función no devuelve nada (204). */
    @POST
    Call<com.google.gson.JsonElement> rpc(@retrofit2.http.Url String ruta, @Body JsonObject body);

    @POST
    Call<Void> post(@retrofit2.http.Url String ruta, @Body JsonObject body);

    @PATCH
    Call<Void> patch(@retrofit2.http.Url String ruta, @Body JsonObject body);

    @DELETE
    Call<Void> delete(@retrofit2.http.Url String ruta);

    // ---- Verificación en dos pasos (TOTP) ----
    @GET("auth/v1/user")
    Call<JsonObject> usuario();

    @POST("auth/v1/factors")
    Call<JsonObject> mfaEnrolar(@Body JsonObject body);

    @DELETE("auth/v1/factors/{id}")
    Call<Void> mfaBorrar(@retrofit2.http.Path("id") String id);

    @POST("auth/v1/factors/{id}/challenge")
    Call<JsonObject> mfaReto(@retrofit2.http.Path("id") String id, @Body JsonObject body);

    @POST("auth/v1/factors/{id}/verify")
    Call<AuthResponse> mfaVerificar(@retrofit2.http.Path("id") String id, @Body JsonObject body);
}
