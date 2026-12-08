(ns bluegenes.components.search.views
  (:require [bluegenes.components.loader :refer [loader mini-loader]]
            [bluegenes.components.search.resultrow :as resulthandler]
            [bluegenes.components.search.filters :as filters]
            [re-frame.core :as re-frame :refer [subscribe dispatch]]
            [oops.core :refer [ocall oget]]
            [bluegenes.route :as route]
            [reagent.core :as reagent]
            [bluegenes.components.top-scroll :as top-scroll]))

(defn active-filter-chips
  "One removable chip per active facet filter, plus a clear-all link for two or more."
  []
  (let [active-filters @(subscribe [:search/active-filters])]
    (when (seq active-filters)
      [:div.active-filters
       (for [[facet filt] active-filters]
         ^{:key facet}
         [:span.filter-chip
          [:span.filter-chip-facet (filters/facet-path->human facet)]
          [:span.filter-chip-value filt]
          [:button {:type "button"
                    :aria-label (str "Remove " filt " filter")
                    :on-click #(dispatch [:search/remove-active-filter facet])}
           "\u00d7"]])
       (when (> (count active-filters) 1)
         [:button.clear-filters {:type "button"
                                 :on-click #(dispatch [:search/remove-active-filter])}
          "Clear all"])])))

(defn results-display
  "One row per result. Filtered results are not output."
  []
  (let [results         (subscribe [:search/results])
        search-keyword  (subscribe [:search/keyword])
        empty-filter?   (subscribe [:search/empty-filter?])
        total-count     (subscribe [:search/total-results-count])]
    (reagent/create-class
     {:component-did-mount
      (fn [_c]
        (dispatch [:search/restore-scroll-position]))
      :reagent-render
      (fn []
        [:div.search-results
         [:div.search-header
          [:h1.search-title
           (str @total-count (if (= 1 @total-count) " result" " results")
                " for \u201c" @search-keyword "\u201d")]
          [active-filter-chips]]

         [:form.result-list
          (doall (for [result @results]
                   ^{:key (:id result)}
                   [resulthandler/result-row {:result result :search-term @search-keyword}]))]

         (cond
           @empty-filter?
           [:div.empty-results
            "No results match the active filters. "
            [:button.agr-btn {:type "button"
                              :on-click #(dispatch [:search/remove-active-filter])}
             "Clear filters"]]

           (zero? (count @results))
           [:div.empty-results
            "No results. Check the spelling, or search for a gene symbol, a protein or a GO term."])])})))

(defn input-new-term []
  (let [search-term @(subscribe [:search-term])]
    [:div
     [:form.searchform
      {:on-submit (fn [evt]
                    ;; Don't submit the form; that just makes a redirect.
                    (ocall evt :preventDefault)
                    (when (not-empty search-term)
                      ;; Set :suggestion-results to nil to force a :bounce-search next
                      ;; time we try to show suggestions, to avoid outdated results.
                      (dispatch [:handle-suggestions])
                      (dispatch [::route/navigate ::route/search nil {:keyword search-term}])))}
      [:svg.icon.icon-search {:aria-hidden true} [:use {:xlinkHref "#icon-search"}]]
      [:input.form-control
       {:type "search"
        :value search-term
        :aria-label "Search term"
        :placeholder "Gene symbol, protein, GO term, publication"
        :on-change #(dispatch [:search/set-search-term (oget % :target :value)])
        :autoFocus true
        :ref (fn [el] (when el (.focus el)))}]
      [:button.agr-btn-primary {:type "submit"} "Search"]]]))

(defn search-form
  "Visual form component which handles submit and change"
  []
  (let [results (subscribe [:search/full-results])
        loading? (subscribe [:search/loading?])
        error (subscribe [:search/error])]
    (fn []
      [:div.search-fullscreen
       [input-new-term]
       (cond
         @loading? [:div.noresponse [loader "results"]]
         @error [:div.response.badresponse
                 [:div.search-results
                  [:div.search-header
                   [:h1.search-title "Search returned an error"]]
                  [:div.empty-results
                   [:code
                    (if-let [msg (-> @error :message not-empty)]
                      msg
                      "This is likely due to network issues. Please check your connection and try again later.")]]]]
         (some? (:results @results)) [:div.response
                                      [filters/facet-display]
                                      [results-display]]
         :else [:div.noresponse
                "Search for a gene symbol, a protein, a GO term or a publication."])])))

(defn selected-dialog []
  (let [active-filter? (subscribe [:search/active-filter?])
        some-selected? (subscribe [:search/some-selected?])
        selected-count (subscribe [:search/selected-count])
        selected-type (subscribe [:search/selected-type])
        loading-remaining? (subscribe [:search/loading-remaining?])]
    (fn []
      (when (and @active-filter? @some-selected?)
        [:div.selected-dialog {:role "region" :aria-label "Selected results"}
         [:span.selected-count (str @selected-count " " @selected-type
                                    (when (> @selected-count 1) "s") " selected")]
         [:button.agr-btn-primary
          {:type "button"
           :on-click #(dispatch [:search/to-results])}
          "View in a table"]
         [:button.agr-btn
          {:type "button"
           :disabled @loading-remaining?
           :on-click #(dispatch [:search/select-all-results])}
          (if @loading-remaining? [mini-loader "tiny"] "Select all")]
         [:button.agr-btn
          {:type "button"
           :on-click #(dispatch [:search/clear-selected])}
          "Clear selection"]]))))

(defn main []
  [:div.container-fluid.search-page
   [search-form]
   [selected-dialog]
   [top-scroll/main]])
