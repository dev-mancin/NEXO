package com.nexo.app.ui;

import androidx.fragment.app.Fragment;

import com.nexo.app.api.RetrofitClient;
import com.nexo.app.api.SupabaseApi;
import com.nexo.app.config.SessionManager;
import com.nexo.app.util.Net;
import com.nexo.app.util.Ui;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public abstract class BaseFragment extends Fragment {

    public interface Ok<T> { void run(T body); }
    public interface Fail { void run(String msg); }

    protected SupabaseApi api() { return RetrofitClient.getApi(); }
    protected SessionManager session() { return RetrofitClient.session(); }
    protected boolean isAdmin() { return session().isAdmin(); }

    /** Ejecuta la llamada y solo notifica si el fragmento sigue adjunto. */
    protected <T> void call(Call<T> c, Ok<T> ok, Fail fail) {
        c.enqueue(new Callback<T>() {
            @Override public void onResponse(Call<T> call, Response<T> r) {
                if (!isAdded()) return;
                if (r.isSuccessful()) ok.run(r.body());
                else fail.run(Net.error(r));
            }
            @Override public void onFailure(Call<T> call, Throwable t) {
                if (!isAdded()) return;
                if (t instanceof java.io.EOFException || t.getCause() instanceof java.io.EOFException) { ok.run(null); return; }   // respuesta vacía
                fail.run("Sin conexión. Revisa tu internet.");
            }
        });
    }

    protected void toast(String m) { if (isAdded()) Ui.toast(requireContext(), m); }
}
