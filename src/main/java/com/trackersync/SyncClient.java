package com.trackersync;

import com.google.gson.Gson;
import java.io.IOException;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Sends a post to the tracker and tells {@link SyncState} how it went.
 * The tracker's address is fixed; the plugin never sends anywhere else.
 */
@Slf4j
@Singleton
class SyncClient
{
	static final HttpUrl ENDPOINT = HttpUrl.get("https://rcdrfsucyrzeslsqzmga.supabase.co/functions/v1/osrs-plugin");

	private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

	private final OkHttpClient okHttpClient;
	private final Gson gson;

	@Inject
	SyncClient(OkHttpClient okHttpClient, Gson gson)
	{
		this.okHttpClient = okHttpClient;
		this.gson = gson;
	}

	String toJson(SyncPost post)
	{
		return gson.toJson(post);
	}

	void send(String code, SyncPost post, SyncState state)
	{
		final String fingerprint = post.fingerprint();
		final String account = post.getAccount();

		Request request = new Request.Builder()
			.url(ENDPOINT)
			.header("Authorization", "Bearer " + code)
			.post(RequestBody.create(JSON, toJson(post)))
			.build();

		state.started();
		okHttpClient.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				log.debug("Could not reach the tracker", e);
				state.failed(System.currentTimeMillis());
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (Response r = response)
				{
					long now = System.currentTimeMillis();
					switch (r.code())
					{
						case 200:
							log.debug("Sent {} timers to the tracker", post.getTimers().size());
							state.succeeded(fingerprint, now);
							break;
						case 401:
							log.warn("The tracker refused the link code. Make a new one on the tracker's Account view and paste it into Tracker Sync.");
							state.refused(code);
							break;
						case 409:
							log.warn("This link code belongs to another character, so nothing was sent for this one.");
							state.wrongAccount(code, account);
							break;
						case 429:
							state.tooSoon(now);
							break;
						default:
							log.debug("The tracker answered {}", r.code());
							state.failed(now);
							break;
					}
				}
			}
		});
	}
}
