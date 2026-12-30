// TMDB proxy + Stremio-style catalog. The key lives only here, as the secret TMDB_API_KEY.
const GENRES = { movie: { Action: 28, Comedy: 35, Crime: 80, Animation: 16, Horror: 27 },
  series: { Action: 10759, Comedy: 35, Crime: 80, Animation: 16, Drama: 18 } };
const LISTS = [['trending', 'Trending'], ['popular', 'Popular'], ['top', 'Top Rated'], ['hindi', 'Hindi'], ['south', 'South Indian'],
  ...['Action', 'Comedy', 'Crime', 'Animation'].map(g => [g, g])];

const json = (body) => new Response(JSON.stringify(body), {
  headers: { 'content-type': 'application/json', 'access-control-allow-origin': '*', 'cache-control': 'public, max-age=3600' } });

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method !== 'GET') return new Response('Not allowed', { status: 405 });

    // Images go through this server too, so blocked image hosts don't matter
    if (/^\/t\/p\/(w\d+|original)\/[\w.-]+$/.test(url.pathname)) {
      const res = await fetch('https://image.tmdb.org' + url.pathname, { cf: { cacheTtl: 604800, cacheEverything: true } });
      return new Response(res.body, { status: res.status, headers: {
        'content-type': res.headers.get('content-type') || 'image/jpeg', 'cache-control': 'public, max-age=604800' } });
    }

    const tmdb = async (path, params = {}) => {
      const q = new URLSearchParams({ ...params, api_key: env.TMDB_API_KEY });
      const res = await fetch(`https://api.themoviedb.org/3/${path}?${q}`, { cf: { cacheTtl: 3600, cacheEverything: true } });
      if (!res.ok) throw new Error('TMDB ' + res.status);
      return res.json();
    };
    const img = (p, size) => (p ? `${url.origin}/t/p/${size}${p}` : null);
    const preview = (m, type) => ({
      id: 'tmdb:' + m.id, type, name: m.title || m.name,
      poster: img(m.poster_path, 'w342'), background: img(m.backdrop_path, 'w780'), description: m.overview,
      releaseInfo: (m.release_date || m.first_air_date || '').slice(0, 4),
      imdbRating: m.vote_average ? m.vote_average.toFixed(1) : null });

    try {
      const path = decodeURIComponent(url.pathname);
      if (path === '/manifest.json') {
        const catalogs = ['movie', 'series'].flatMap(type => LISTS
          .filter(([id]) => !GENRES.movie[id] || GENRES[type][id])
          .map(([id, name]) => ({ type, id, name, extra: id === 'popular' ? [{ name: 'search' }] : [] })));
        return json({ id: 'app.tmdb.builtin', version: '1.0.0', name: 'TMDB', description: 'Built-in movie data',
          types: ['movie', 'series'], resources: ['catalog', 'meta'], idPrefixes: ['tmdb:', 'tt'], catalogs });
      }

      let m = path.match(/^\/catalog\/(movie|series)\/(\w+)(?:\/search=(.+))?\.json$/);
      if (m) {
        const [, type, id, search] = m;
        const kind = type === 'series' ? 'tv' : 'movie';
        const discover = (extra) => tmdb('discover/' + kind, { sort_by: 'popularity.desc', ...extra });
        const data = search ? await tmdb('search/' + kind, { query: search })
          : id === 'trending' ? await tmdb(`trending/${kind}/week`)
          : id === 'popular' ? await tmdb(kind + '/popular')
          : id === 'top' ? await tmdb(kind + '/top_rated')
          : id === 'hindi' ? await discover({ with_original_language: 'hi' })
          : id === 'south' ? await discover({ with_original_language: 'ta|te|ml|kn' })
          : await discover({ with_genres: GENRES[type][id] });
        return json({ metas: data.results.map(r => preview(r, type)) });
      }

      m = path.match(/^\/meta\/(movie|series)\/(tt\d+|tmdb:\d+)\.json$/);
      if (m) {
        const [, type, id] = m;
        const kind = type === 'series' ? 'tv' : 'movie';
        const num = id.startsWith('tmdb:') ? id.slice(5)
          : (await tmdb('find/' + id, { external_source: 'imdb_id' }))[kind + '_results'][0]?.id;
        if (!num) return json({ meta: null });
        const d = await tmdb(`${kind}/${num}`, { append_to_response: 'credits,external_ids' });
        const imdb = d.external_ids?.imdb_id || null;
        let videos = [];
        if (kind === 'tv') {
          const seasons = (d.seasons || []).map(s => s.season_number);
          for (let i = 0; i < seasons.length; i += 20) {
            const chunk = seasons.slice(i, i + 20);
            const more = await tmdb('tv/' + num, { append_to_response: chunk.map(n => 'season/' + n).join(',') });
            for (const n of chunk) for (const e of more['season/' + n]?.episodes || []) videos.push({
              id: `${imdb || 'tmdb:' + num}:${n}:${e.episode_number}`, season: n, episode: e.episode_number,
              title: e.name, overview: e.overview, released: e.air_date, thumbnail: img(e.still_path, 'w300') });
          }
          videos.sort((a, b) => (a.season || 99) - (b.season || 99) || a.episode - b.episode);
        }
        const directors = d.created_by?.length ? d.created_by : (d.credits?.crew || []).filter(c => c.job === 'Director');
        return json({ meta: { ...preview(d, type), id, imdb_id: imdb, moviedb_id: d.id,
          runtime: d.runtime ? d.runtime + ' min' : null, genres: (d.genres || []).map(g => g.name),
          cast: (d.credits?.cast || []).slice(0, 10).map(c => c.name), director: directors.map(c => c.name), videos } });
      }
      return new Response('Not found', { status: 404 });
    } catch (e) {
      return new Response('Upstream error', { status: 502 });
    }
  }
};
